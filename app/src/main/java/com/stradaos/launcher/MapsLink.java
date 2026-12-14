package com.stradaos.launcher;

import android.content.Intent;
import android.net.Uri;

import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * KuwaitStyle 1.0.15: turns the navigation links shared from WhatsApp or any other app (Google Maps URLs,
 * geo: and google.navigation: intents) into a destination for the built-in Kuwait Finder navigation.
 */
public final class MapsLink {

    public static class Dest {
        public double lat = Double.NaN, lon = Double.NaN;
        public String name;   // label the link carries (place name), when there is one
        public String query;  // place/address text to look up when the link has no coordinates
        public double biasLat = Double.NaN, biasLon = Double.NaN;

        public boolean hasCoords() { return valid(lat, lon); }
    }

    private static final Pattern DATA_COORDS = Pattern.compile("!3d(-?[0-9]+(?:\\.[0-9]+)?)!4d(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern AT_COORDS = Pattern.compile("@(-?[0-9]+(?:\\.[0-9]+)?),(-?[0-9]+(?:\\.[0-9]+)?)");

    private MapsLink() { }

    public static boolean isMapsIntent(Intent i) {
        if (i == null || !Intent.ACTION_VIEW.equals(i.getAction())) return false;
        Uri u = i.getData();
        return u != null && isMapsUri(u.toString());
    }

    public static boolean isMapsUri(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        int colon = s.indexOf(':');
        if (colon <= 0) return false;
        String scheme = s.substring(0, colon).toLowerCase(Locale.US);
        if ("geo".equals(scheme) || "google.navigation".equals(scheme)) return true;
        if (!"http".equals(scheme) && !"https".equals(scheme)) return false;
        Uri u;
        try { u = Uri.parse(s); } catch (Throwable e) { return false; }
        String host = u.getHost();
        if (host == null) return false;
        host = host.toLowerCase(Locale.US);
        String path = u.getPath();
        if (path == null) path = "";
        if ("maps.app.goo.gl".equals(host)) return true;
        if ("goo.gl".equals(host)) return path.startsWith("/maps");
        if (host.startsWith("maps.google.")) return true;
        return isGoogleHost(host) && (path.equals("/maps") || path.startsWith("/maps/"));
    }

    private static boolean isGoogleHost(String host) {
        return host.matches("^(www\\.)?google\\.[a-z]{2,3}(\\.[a-z]{2})?$");
    }

    public static boolean isShortLink(String raw) {
        if (raw == null) return false;
        try {
            Uri u = Uri.parse(raw.trim());
            String host = u.getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.US);
            if ("maps.app.goo.gl".equals(host)) return true;
            String path = u.getPath();
            return "goo.gl".equals(host) && path != null && path.startsWith("/maps");
        } catch (Throwable e) {
            return false;
        }
    }

    /** Follows the redirects of a maps.app.goo.gl / goo.gl/maps link; returns the final URL or null. */
    public static String resolveShortLink(String raw, int timeoutMs) {
        String cur = raw;
        for (int hop = 0; hop < 8; hop++) {
            if (!isShortLink(cur)) return cur;
            HttpURLConnection c = null;
            try {
                URL url = new URL(cur);
                c = (HttpURLConnection) url.openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(timeoutMs);
                c.setReadTimeout(timeoutMs);
                c.setRequestMethod("GET");
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 9) KuwaitStyle");
                c.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*");
                int code = c.getResponseCode();
                String loc = c.getHeaderField("Location");
                if (code >= 300 && code < 400 && loc != null && loc.length() > 0) {
                    String next = new URL(url, loc).toString();
                    if (next.equals(cur)) return null;
                    cur = next;
                    continue;
                }
                return null;
            } catch (Throwable e) {
                return null;
            } finally {
                if (c != null) try { c.disconnect(); } catch (Throwable ignored) { }
            }
        }
        return isShortLink(cur) ? null : cur;
    }

    public static Dest parse(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        int colon = s.indexOf(':');
        if (colon <= 0) return null;
        String scheme = s.substring(0, colon).toLowerCase(Locale.US);
        try {
            if ("geo".equals(scheme)) return parseGeo(s);
            if ("google.navigation".equals(scheme)) return parseGoogleNav(s);
            if ("http".equals(scheme) || "https".equals(scheme)) return parseWeb(s);
        } catch (Throwable ignored) { }
        return null;
    }

    private static Dest parseGeo(String s) {
        String rest = s.substring(s.indexOf(':') + 1);
        int hash = rest.indexOf('#');
        if (hash >= 0) rest = rest.substring(0, hash);
        String base, query;
        int qm = rest.indexOf('?');
        if (qm >= 0) { base = rest.substring(0, qm); query = rest.substring(qm + 1); }
        else { base = rest; query = ""; }
        String q = param(query, "q");
        if (q == null) q = param(query, "query");
        Dest d = new Dest();
        double[] bc = baseCoords(base);
        if (q != null && q.trim().length() > 0) {
            String label = labelOf(q);
            double[] qc = coordsOf(q);
            if (qc != null) {
                d.lat = qc[0]; d.lon = qc[1];
                d.name = label != null ? label : labelOf(base);
                return d;
            }
            String text = q.trim();
            if (bc == null && looksLikePair(text)) return null;   // e.g. 0,0 placeholder
            d.query = text;
            if (bc != null) { d.biasLat = bc[0]; d.biasLon = bc[1]; }
            return d;
        }
        if (bc != null) {
            d.lat = bc[0]; d.lon = bc[1];
            d.name = labelOf(base);
            return d;
        }
        return null;
    }

    private static Dest parseGoogleNav(String s) {
        String rest = s.substring(s.indexOf(':') + 1);
        int hash = rest.indexOf('#');
        if (hash >= 0) rest = rest.substring(0, hash);
        if (rest.startsWith("?")) rest = rest.substring(1);
        String q = param(rest, "q");
        if (q == null) q = param(rest, "destination");
        if (q == null || q.trim().length() == 0) return null;
        return fromValue(q, null);
    }

    private static Dest parseWeb(String s) {
        Uri u = Uri.parse(s);
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.US);
        if (isShortLink(s) || "maps.app.goo.gl".equals(host)) return null;   // needs resolveShortLink first

        Dest d = new Dest();
        String destParam = firstNonEmpty(getParam(u, "destination"), getParam(u, "daddr"));
        if (destParam != null && !destParam.toLowerCase(Locale.US).startsWith("place_id:")) {
            Dest v = fromValue(destParam, null);
            if (v != null) return v;
        }

        List<String> segs = segments(u);
        String pathName = null, pathQuery = null, dirDest = null;
        double[] pathCoords = null;
        for (int i = 0; i < segs.size(); i++) {
            String seg = segs.get(i);
            String low = seg.toLowerCase(Locale.US);
            if ("place".equals(low) && i + 1 < segs.size()) {
                String nxt = segs.get(i + 1);
                if (!nxt.startsWith("@") && !nxt.toLowerCase(Locale.US).startsWith("data=")) {
                    double[] c = coordsOf(nxt);
                    if (c != null) pathCoords = c;
                    else if (pathName == null) pathName = cleanName(nxt);
                }
            } else if ("search".equals(low) && i + 1 < segs.size()) {
                String nxt = segs.get(i + 1);
                if (!nxt.startsWith("@") && !nxt.toLowerCase(Locale.US).startsWith("data=")) pathQuery = cleanName(nxt);
            } else if ("dir".equals(low)) {
                for (int j = i + 1; j < segs.size(); j++) {
                    String sj = segs.get(j);
                    String lj = sj.toLowerCase(Locale.US);
                    if (lj.startsWith("data=") || lj.startsWith("am=") || sj.startsWith("@")) break;
                    if (sj.trim().length() > 0) dirDest = sj.trim();
                }
            }
        }

        if (dirDest != null) {
            Dest v = fromValue(dirDest, pathName);
            if (v != null) return v;
        }

        String data = getParam(u, "data");
        double[] dataC = dataCoords(data);
        if (dataC == null) dataC = dataCoords(s);
        if (dataC != null) {
            d.lat = dataC[0]; d.lon = dataC[1];
            d.name = pathName;
            return d;
        }

        String q = firstNonEmpty(getParam(u, "q"), getParam(u, "query"));
        if (q != null && q.trim().length() > 0) {
            String label = labelOf(q);
            double[] qc = coordsOf(q);
            if (qc != null) {
                d.lat = qc[0]; d.lon = qc[1];
                d.name = label != null ? label : pathName;
                return d;
            }
            if (looksLikePair(q.trim())) return null;
            d.query = q.trim();
            setBias(d, u);
            return d;
        }

        if (pathCoords != null) {
            d.lat = pathCoords[0]; d.lon = pathCoords[1];
            d.name = pathName;
            return d;
        }

        if (pathQuery != null && pathQuery.length() > 0) {
            Dest v = fromValue(pathQuery, null);
            if (v != null) {
                if (v.query != null) setBias(v, u);
                return v;
            }
        }

        double[] at = atCoords(s);
        if (at != null) {
            d.lat = at[0]; d.lon = at[1];
            d.name = pathName;
            return d;
        }

        if (pathName != null && pathName.length() > 0) {
            d.query = pathName;
            setBias(d, u);
            return d;
        }

        double[] lc = coordsOf(getParam(u, "center"));
        if (lc == null) lc = coordsOf(getParam(u, "ll"));
        if (lc != null) {
            d.lat = lc[0]; d.lon = lc[1];
            d.name = null;
            return d;
        }
        return null;
    }

    private static Dest fromValue(String value, String labelFromPath) {
        if (value == null) return null;
        String t = value.trim();
        if (t.length() == 0) return null;
        Dest d = new Dest();
        String label = labelOf(t);
        double[] c = coordsOf(t);
        if (c != null) {
            d.lat = c[0]; d.lon = c[1];
            d.name = label != null ? label : labelFromPath;
            return d;
        }
        if (looksLikePair(t)) return null;   // e.g. 0,0 placeholder
        d.query = t;
        return d;
    }

    private static void setBias(Dest d, Uri u) {
        String s = u.toString();
        double[] at = atCoords(s);
        if (at == null) at = coordsOf(getParam(u, "ll"));
        if (at == null) at = coordsOf(getParam(u, "center"));
        if (at != null) { d.biasLat = at[0]; d.biasLon = at[1]; }
    }

    private static double[] dataCoords(String data) {
        if (data == null || data.length() == 0) return null;
        Matcher m = DATA_COORDS.matcher(data);
        if (!m.find()) return null;
        try {
            double la = Double.parseDouble(m.group(1)), lo = Double.parseDouble(m.group(2));
            return valid(la, lo) ? new double[]{la, lo} : null;
        } catch (Throwable e) {
            return null;
        }
    }

    private static double[] atCoords(String s) {
        if (s == null) return null;
        Matcher m = AT_COORDS.matcher(s);
        while (m.find()) {
            try {
                double la = Double.parseDouble(m.group(1)), lo = Double.parseDouble(m.group(2));
                if (valid(la, lo)) return new double[]{la, lo};
            } catch (Throwable ignored) { }
        }
        return null;
    }

    private static double[] baseCoords(String base) {
        if (base == null) return null;
        String[] parts = base.trim().split(",");
        if (parts.length < 2) return null;
        try {
            double la = Double.parseDouble(parts[0].trim());
            double lo = Double.parseDouble(parts[1].trim());
            return valid(la, lo) ? new double[]{la, lo} : null;
        } catch (Throwable e) {
            return null;
        }
    }

    private static double[] coordsOf(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.length() == 0) return null;
        int paren = t.indexOf('(');
        if (paren > 0) t = t.substring(0, paren).trim();
        if (t.toLowerCase(Locale.US).startsWith("loc:")) t = t.substring(4).trim();
        int comma = t.indexOf(',');
        if (comma <= 0) return null;
        String a = t.substring(0, comma).trim();
        String b = t.substring(comma + 1).trim();
        int comma2 = b.indexOf(',');
        if (comma2 > 0) b = b.substring(0, comma2).trim();
        try {
            double la = Double.parseDouble(a), lo = Double.parseDouble(b);
            return valid(la, lo) ? new double[]{la, lo} : null;
        } catch (Throwable e) {
            return null;
        }
    }

    /** Coordinate-like text (two numbers separated by a comma), even if it is 0,0 and therefore not a destination. */
    private static boolean looksLikePair(String t) {
        if (t == null) return false;
        int paren = t.indexOf('(');
        if (paren > 0) t = t.substring(0, paren).trim();
        if (t.toLowerCase(Locale.US).startsWith("loc:")) t = t.substring(4).trim();
        int comma = t.indexOf(',');
        if (comma <= 0) return false;
        String a = t.substring(0, comma).trim(), b = t.substring(comma + 1).trim();
        int comma2 = b.indexOf(',');
        if (comma2 > 0) b = b.substring(0, comma2).trim();
        try {
            Double.parseDouble(a);
            Double.parseDouble(b);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static String labelOf(String s) {
        if (s == null) return null;
        int l = s.indexOf('(');
        int r = s.lastIndexOf(')');
        if (l >= 0 && r > l) {
            String lab = s.substring(l + 1, r).trim();
            return lab.length() > 0 ? lab : null;
        }
        return null;
    }

    private static String cleanName(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.length() == 0) return null;
        if (coordsOf(t) != null || looksLikePair(t)) return null;
        return t;
    }

    private static boolean valid(double la, double lo) {
        if (Double.isNaN(la) || Double.isNaN(lo)) return false;
        if (la < -90 || la > 90 || lo < -180 || lo > 180) return false;
        return Math.abs(la) > 0.0001 || Math.abs(lo) > 0.0001;
    }

    private static String firstNonEmpty(String a, String b) {
        if (a != null && a.trim().length() > 0) return a;
        if (b != null && b.trim().length() > 0) return b;
        return null;
    }

    private static String getParam(Uri u, String key) {
        try { return u.getQueryParameter(key); } catch (Throwable e) { return null; }
    }

    private static List<String> segments(Uri u) {
        List<String> out = new ArrayList<String>();
        String p = u.getEncodedPath();
        if (p == null) return out;
        for (String seg : p.split("/")) {
            if (seg.length() == 0) continue;
            out.add(dec(seg));
        }
        return out;
    }

    private static String param(String query, String key) {
        if (query == null || query.length() == 0) return null;
        String q = query.startsWith("?") ? query.substring(1) : query;
        for (String part : q.split("&")) {
            if (part.length() == 0) continue;
            int eq = part.indexOf('=');
            String k = eq >= 0 ? part.substring(0, eq) : part;
            if (!k.equals(key)) continue;
            String v = eq >= 0 ? part.substring(eq + 1) : "";
            return dec(v);
        }
        return null;
    }

    private static String dec(String s) {
        try { return URLDecoder.decode(s, "UTF-8"); } catch (Throwable e) { return s; }
    }
}
