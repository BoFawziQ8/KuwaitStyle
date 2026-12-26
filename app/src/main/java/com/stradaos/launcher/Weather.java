package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Address;
import android.location.Geocoder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Clima actual: dentro de Kuwait, met.gov.kw (fuente oficial); fuera, Open-Meteo (sin clave). */
public class Weather {

    public static class Now {
        public double temp;
        public int code;
        public boolean day = true;
        public String city;
        public String unit = "C";
        /** «met» = datos de www.met.gov.kw; «open-meteo» = fuente abierta (fuera de Kuwait o si la oficial falla). */
        public String src = "";
        public String station;   // estación oficial usada (met.gov.kw)
        public String desc;      // texto oficial del pronóstico de hoy (met.gov.kw)
        public final List<Alert> alerts = new ArrayList<Alert>();   // avisos oficiales de met.gov.kw
        // 2.18: detalle (si Open-Meteo no lo manda, quedan vacíos y el inicio muestra solo lo de antes)
        public double feels = Double.NaN, wind = Double.NaN;
        public int humidity = -1;
        public String windUnit = "km/h";
        public final List<Hour> hours = new ArrayList<Hour>();   // próximas 12 horas desde la actual
        public final List<Day> days = new ArrayList<Day>();      // hoy y los 4 días siguientes
        /** 2.30 (#46): si viene del pronóstico guardado (sin internet), cuándo se descargó (ms); 0 = recién descargado. */
        public long cachedAt;
        public Day today() { return days.isEmpty() ? null : days.get(0); }
    }

    public static class Hour { public int hour; public double temp; public int code; public int rain = -1; public boolean day = true; }
    public static class Day { public String date; public double hi, lo; public int code; public int rain = -1; }

    /** Aviso oficial de met.gov.kw tal como lo muestra la web: nivel, ícono, fenómeno, descripción y tabla de datos. */
    public static class Alert {
        public String level;   // banner: «تنويه جوي» / «Weather Watch»
        public String kind;    // fenómeno: «ضباب» / «Fog»
        public String text;    // descripción completa
        public String icon;    // ícono oficial sin tamaño: «fog_watch»
        public int color;      // color del banner oficial (0 = el de la app)
        public final List<String[]> fields = new ArrayList<String[]>();   // filas: etiqueta, valor
        public boolean isEmpty() {
            return (level == null || level.length() == 0) && (kind == null || kind.length() == 0)
                    && (text == null || text.length() == 0) && fields.isEmpty();
        }
    }

    public interface Listener { void onWeather(Now n, String error); }

    static String lastError = "—";

    /** Se ejecuta en un hilo aparte; el resultado llega por el listener (en ese mismo hilo). */
    public static void fetch(final Context c, final double lat, final double lon, final Listener l) {
        new Thread(new Runnable() {
            public void run() {
                SharedPreferences p = c.getSharedPreferences("launcher", 0);
                boolean f = "F".equals(p.getString("temp_unit", "C"));
                boolean kw = LiveMapView.inKuwait(lat, lon);
                Now n = null;
                if (kw) n = fetchMet(c, lat, lon, f);   // dentro de Kuwait: datos oficiales de met.gov.kw
                if (n == null) {
                    for (String scheme : Canal.PLAY ? new String[]{"https://"} : new String[]{"https://", "http://"}) {   // Play (Android 6+): solo cifrado
                        // sin cifrar (solo si falla https, en Android 4.x) se envía la posición redondeada a ~10 km
                        boolean plain = scheme.startsWith("http:");
                        String q = String.format(Locale.US,
                                "api.open-meteo.com/v1/forecast?latitude=%s&longitude=%s&current=temperature_2m,weather_code,is_day,apparent_temperature,relative_humidity_2m,wind_speed_10m"
                                + "&hourly=temperature_2m,weather_code,precipitation_probability,is_day"
                                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=5&timezone=auto%s",
                                coord(lat, plain), coord(lon, plain), f ? "&temperature_unit=fahrenheit&wind_speed_unit=mph" : "");
                        try {
                            String body = new String(Net.get(scheme + q, 10000), "UTF-8");
                            JSONObject root = new JSONObject(body);
                            JSONObject cur = root.getJSONObject("current");
                            n = new Now();
                            n.temp = cur.getDouble("temperature_2m");
                            n.code = cur.optInt("weather_code", 0);
                            n.day = cur.optInt("is_day", 1) == 1;
                            n.unit = f ? "F" : "C";
                            n.windUnit = f ? "mph" : "km/h";
                            n.src = "open-meteo";
                            try { parseDetail(root, cur, n); } catch (Throwable ignored) { }
                            save(c, root, lat, lon, f);
                            break;
                        } catch (Throwable e) {
                            lastError = e.toString();
                        }
                    }
                }
                if (n == null && kw) n = fromMetCache(c, lat, lon, f);   // sin internet: último dato oficial guardado
                if (n == null) n = fromCache(c, lat, lon, f);   // sin internet: el último pronóstico guardado
                if (n == null) { l.onWeather(null, lastError); return; }
                n.city = city(c, lat, lon);
                l.onWeather(n, null);
            }
        }).start();
    }

    // ── 2.30 (#46): pronóstico guardado para cuando no hay internet ──
    static final String CACHE = "weather_cache.json";
    static final long CACHE_MAX_MS = 5L * 24 * 3600 * 1000;   // el pronóstico cubre 5 días

    /** Guarda la respuesta completa de Open-Meteo (5 días, hora por hora). Si falla, no pasa nada. */
    static void save(Context c, JSONObject root, double lat, double lon, boolean f) {
        try {
            JSONObject w = new JSONObject();
            w.put("at", System.currentTimeMillis());
            w.put("lat", lat);
            w.put("lon", lon);
            w.put("f", f);
            w.put("data", root);
            java.io.FileOutputStream o = c.openFileOutput(CACHE, 0);
            try { o.write(w.toString().getBytes("UTF-8")); } finally { o.close(); }
        } catch (Throwable ignored) { }
    }

    /**
     * Sin internet: arma el clima de esta hora con el pronóstico guardado, si es de los últimos 5 días, de la misma unidad
     * y de menos de ~100 km de aquí. La hora se toma del reloj con el huso del pronóstico. null si no sirve.
     */
    static Now fromCache(Context c, double lat, double lon, boolean f) {
        try {
            java.io.FileInputStream in = c.openFileInput(CACHE);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            try { byte[] b = new byte[8192]; int r; while ((r = in.read(b)) > 0) bo.write(b, 0, r); } finally { in.close(); }
            JSONObject w = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            long at = w.getLong("at"), now = System.currentTimeMillis();
            if (now < at || now - at > CACHE_MAX_MS) return null;
            if (w.optBoolean("f", false) != f) return null;
            if (Math.abs(w.getDouble("lat") - lat) > 1 || Math.abs(w.getDouble("lon") - lon) > 1) return null;
            JSONObject root = w.getJSONObject("data");
            long off = root.optLong("utc_offset_seconds", 0) * 1000L;
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US);
            fmt.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            String key = fmt.format(new java.util.Date(now + off));   // «2026-11-21T14», hora local del pronóstico
            JSONObject hr = root.getJSONObject("hourly");
            JSONArray t = hr.getJSONArray("time"), te = hr.getJSONArray("temperature_2m");
            JSONArray wc = hr.optJSONArray("weather_code"), dy = hr.optJSONArray("is_day");
            int i = -1;
            for (int k = 0; k < t.length(); k++) if (t.getString(k).startsWith(key)) { i = k; break; }
            if (i < 0 || te.isNull(i)) return null;
            JSONObject cur = new JSONObject();
            cur.put("time", key + ":00");
            cur.put("temperature_2m", te.getDouble(i));
            Now n = new Now();
            n.temp = te.getDouble(i);
            n.code = wc != null ? wc.optInt(i, 0) : 0;
            n.day = dy == null || dy.optInt(i, 1) == 1;
            n.unit = f ? "F" : "C";
            n.windUnit = f ? "mph" : "km/h";
            n.src = "open-meteo";
            n.cachedAt = at;
            parseDetail(root, cur, n);   // sensación, humedad y viento quedan vacíos: no vienen por hora
            return n;
        } catch (Throwable e) {
            return null;
        }
    }

    /** Sensación, humedad, viento, próximas horas y días. Cualquier dato que falte se deja vacío. */
    static void parseDetail(JSONObject root, JSONObject cur, Now n) throws Exception {
        n.feels = cur.optDouble("apparent_temperature", Double.NaN);
        n.humidity = cur.has("relative_humidity_2m") ? (int) Math.round(cur.optDouble("relative_humidity_2m", -1)) : -1;
        n.wind = cur.optDouble("wind_speed_10m", Double.NaN);
        String now = cur.optString("time", "");
        JSONObject hr = root.optJSONObject("hourly");
        if (hr != null) {
            JSONArray t = hr.getJSONArray("time"), te = hr.getJSONArray("temperature_2m");
            JSONArray wc = hr.optJSONArray("weather_code"), pr = hr.optJSONArray("precipitation_probability"), dy = hr.optJSONArray("is_day");
            String key = now.length() >= 13 ? now.substring(0, 13) : "";   // «2026-11-12T14»
            int start = 0;
            for (int i = 0; i < t.length(); i++) if (t.getString(i).compareTo(key) >= 0) { start = i; break; }
            for (int i = start; i < t.length() && n.hours.size() < 12; i++) {
                if (te.isNull(i)) continue;
                Hour h = new Hour();
                String ts = t.getString(i);
                h.hour = ts.length() >= 13 ? Integer.parseInt(ts.substring(11, 13)) : 0;
                h.temp = te.getDouble(i);
                h.code = wc != null ? wc.optInt(i, 0) : 0;
                h.rain = pr != null && !pr.isNull(i) ? pr.optInt(i, -1) : -1;
                h.day = dy == null || dy.optInt(i, 1) == 1;
                n.hours.add(h);
            }
        }
        JSONObject d = root.optJSONObject("daily");
        if (d != null) {
            JSONArray t = d.getJSONArray("time"), hi = d.getJSONArray("temperature_2m_max"), lo = d.getJSONArray("temperature_2m_min");
            JSONArray wc = d.optJSONArray("weather_code"), pr = d.optJSONArray("precipitation_probability_max");
            for (int i = 0; i < t.length() && n.days.size() < 5; i++) {
                if (hi.isNull(i) || lo.isNull(i)) continue;
                if (now.length() >= 10 && t.getString(i).compareTo(now.substring(0, 10)) < 0) continue;   // días ya pasados (pronóstico guardado)
                Day x = new Day();
                x.date = t.getString(i);
                x.hi = hi.getDouble(i);
                x.lo = lo.getDouble(i);
                x.code = wc != null ? wc.optInt(i, 0) : 0;
                x.rain = pr != null && !pr.isNull(i) ? pr.optInt(i, -1) : -1;
                n.days.add(x);
            }
        }
    }

    // ── met.gov.kw: datos oficiales dentro de Kuwait ──
    // La web móvil oficial carga sus fragmentos por POST a updater.php (link=...) y las observaciones por
    // POST a observations_data_get.php (stn=códigos&lang=eng|arb). Si algo falla, fetch() vuelve a Open-Meteo.

    static final String MET = "https://www.met.gov.kw/mobile/";
    static final String MET_CACHE = "weather_met_cache.json";

    /** Estaciones oficiales: código, latitud, longitud (aproximadas; se elige la más cercana con dato). */
    static final String[][] MET_ST = {
        {"40582", "29.2266", "47.9689"},   // Kuwait Airport
        {"40581", "29.3759", "47.9774"},   // Kuwait City
        {"40585", "29.3340", "48.0830"},   // Salmiyah
        {"40580", "29.2950", "47.9300"},   // Rabyah
        {"40583", "29.0700", "48.1400"},   // Ahmadi Oil Pier
        {"40572", "29.2500", "48.4000"},   // South Dolphin
        {"40586", "29.3400", "47.6800"},   // Jahra
        {"40587", "29.2700", "47.7500"},   // Sulaibiya
        {"40592", "28.6000", "47.9300"},   // Wafra
        {"40550", "30.0500", "47.7000"},   // Abdaly
        {"40594", "28.5500", "48.3500"},   // Nuwasib
        {"40570", "29.2800", "46.8000"},   // Salmy
        {"40573", "29.0500", "47.5500"},   // Abraque Al Habari
        {"40551", "29.9000", "46.9000"},   // Mitribah
        {"40553", "29.9000", "47.1500"},   // Sabriya
        {"40590", "29.0800", "47.1000"},   // Minagish
        {"40598", "28.9500", "47.5500"},   // Umm Qudayr
        {"40595", "28.9500", "48.8000"},   // Qaruh Island
        {"40568", "29.6200", "48.2500"},   // Bubiyan Island
        {"40552", "29.2000", "48.0800"},   // Jal Aliya
        {"40569", "29.3000", "48.3500"},   // Beacon N6
        {"40588", "29.4500", "48.3000"},   // Failaka Island
        {"40597", "28.9500", "48.6000"},   // Umm Mudayrah
        {"40596", "28.9800", "48.7000"}    // Umm Al Maradim
    };

    static final String RE_FDAY = "<div\\s+class=['\"]row['\"]\\s+style=\"margin-top:\\s*50px\"\\s*>";
    static final String RE_FICON = "forecast_icons/(\\d+)\\.png";
    static final String RE_FHI = "icon-arrow-up\"></span>\\s*([+-]?\\d+)";
    static final String RE_FLO = "icon-arrow-down\"></span>\\s*([+-]?\\d+)";
    static final String RE_FDESC = "(?s)<div\\s+class=['\"]col-xs-12['\"]\\s+style=\"[^\"]*padding-top:\\s*25px[^\"]*\"[^>]*>(.*?)</div>";

    static Now fetchMet(Context c, double lat, double lon, boolean f) {
        try {
            boolean ar = "ar".equals(I18n.lang);
            String lang = ar ? "arb" : "eng";
            Now n = fetchMetObs(lat, lon, f, lang);
            if (n == null) return null;
            try { loadMetForecast(n, lang, f); } catch (Throwable e) { lastError = "met forecast: " + e; }
            try { loadMetAlerts(n, lang); } catch (Throwable e) { lastError = "met alerts: " + e; }
            saveMet(c, n, lat, lon, f);
            return n;
        } catch (Throwable e) {
            lastError = "met: " + e;
            return null;
        }
    }

    static String post(String url, String body, int timeoutMs) throws Exception {
        java.net.HttpURLConnection c = Net.open(url, timeoutMs);
        try {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8");
            c.setRequestProperty("Accept", "*/*");
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) KuwaitStyle");
            java.io.OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
            int code = c.getResponseCode();
            java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null) throw new Exception("HTTP " + code);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            try {
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            } finally { in.close(); }
            if (code >= 400) throw new Exception("HTTP " + code);
            return new String(out.toByteArray(), "UTF-8");
        } finally { c.disconnect(); }
    }

    /** Observaciones actuales de la estación oficial con dato más cercana a la posición. */
    static Now fetchMetObs(double lat, double lon, boolean f, String lang) throws Exception {
        StringBuilder stn = new StringBuilder();
        for (int i = 0; i < MET_ST.length; i++) {
            if (i > 0) stn.append(',');
            stn.append(MET_ST[i][0]);
        }
        String body = post(MET + "observations/observations_data_get.php", "stn=" + stn + "&lang=" + lang, 10000);
        JSONObject j = new JSONObject(body);
        int best = -1;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < MET_ST.length; i++) {
            if (Double.isNaN(num(str(j, "temp_" + i), Double.NaN))) continue;
            double dLat = lat - Double.parseDouble(MET_ST[i][1]);
            double dLon = (lon - Double.parseDouble(MET_ST[i][2])) * Math.cos(Math.toRadians((lat + Double.parseDouble(MET_ST[i][1])) / 2));
            double d = dLat * dLat + dLon * dLon;
            if (d < bd) { bd = d; best = i; }
        }
        if (best < 0) return null;
        double t = num(str(j, "temp_" + best), Double.NaN);
        if (Double.isNaN(t)) return null;
        Now n = new Now();
        n.src = "met";
        n.code = -1;
        n.unit = f ? "F" : "C";
        n.windUnit = f ? "mph" : "km/h";
        n.temp = f ? t * 9 / 5 + 32 : t;
        double fl = num(str(j, "hindex_" + best), Double.NaN);
        n.feels = Double.isNaN(fl) ? Double.NaN : (f ? fl * 9 / 5 + 32 : fl);
        double hm = num(str(j, "hum_" + best), -1);
        n.humidity = hm < 0 ? -1 : (int) Math.round(hm);
        double ws = num(str(j, "wnd_spd_" + best), Double.NaN);
        n.wind = Double.isNaN(ws) ? Double.NaN : (f ? ws / 1.609344 : ws);
        n.station = decodeHtml(str(j, "stn_name_" + best)).trim();
        if (n.station.length() == 0) n.station = null;
        return n;
    }

    /** Pronóstico oficial de 5 días (fragmento HTML de la web móvil) → días + estado de hoy. */
    static void loadMetForecast(Now n, String lang, boolean f) throws Exception {
        String body = post(MET + "updater.php", "link=" + URLEncoder.encode("forecasts/forecasts_" + lang + ".php", "UTF-8"), 10000);
        String html = decodeHtml(body);
        String[] parts = html.split(RE_FDAY, -1);
        if (parts.length < 2) return;
        java.util.Calendar today = java.util.Calendar.getInstance();
        today.set(java.util.Calendar.HOUR_OF_DAY, 0);
        today.set(java.util.Calendar.MINUTE, 0);
        today.set(java.util.Calendar.SECOND, 0);
        today.set(java.util.Calendar.MILLISECOND, 0);
        // el primer bloque es el día de emisión («Issue Date : 18:00 2026/12/15»): puede ser ayer si se emitió anoche
        java.util.Calendar base = (java.util.Calendar) today.clone();
        Matcher mis = Pattern.compile("(\\d{4})/(\\d{2})/(\\d{2})").matcher(html);
        if (mis.find()) {
            try {
                java.util.Calendar ic = java.util.Calendar.getInstance();
                ic.clear();
                ic.set(Integer.parseInt(mis.group(1)), Integer.parseInt(mis.group(2)) - 1, Integer.parseInt(mis.group(3)));
                if (ic.getTimeInMillis() <= today.getTimeInMillis() && ic.getTimeInMillis() >= today.getTimeInMillis() - 2 * 86400000L) base = ic;
            } catch (Throwable ignored) { }
        }
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Pattern pIcon = Pattern.compile(RE_FICON), pHi = Pattern.compile(RE_FHI), pLo = Pattern.compile(RE_FLO), pDesc = Pattern.compile(RE_FDESC);
        for (int i = 1; i < parts.length && n.days.size() < 5; i++) {
            String blk = parts[i];
            java.util.Calendar dc = (java.util.Calendar) base.clone();
            dc.add(java.util.Calendar.DATE, i - 1);
            if (dc.getTimeInMillis() < today.getTimeInMillis()) continue;   // día ya pasado (emisión de anoche)
            Matcher mu = pHi.matcher(blk), md = pLo.matcher(blk);
            if (!mu.find() || !md.find()) continue;
            double hi = Double.parseDouble(mu.group(1)), lo = Double.parseDouble(md.group(1));
            Matcher mi = pIcon.matcher(blk);
            int ic = mi.find() ? Integer.parseInt(mi.group(1)) : -1;
            Day d = new Day();
            d.date = fmt.format(dc.getTime());
            d.hi = f ? hi * 9 / 5 + 32 : hi;
            d.lo = f ? lo * 9 / 5 + 32 : lo;
            d.code = metCode(ic);
            d.rain = -1;
            n.days.add(d);
            if (n.days.size() == 1) {
                n.code = d.code;
                n.day = !(ic == 50 || ic == 51 || ic == 53 || ic == 55);
                Matcher mdesc = pDesc.matcher(blk);
                if (mdesc.find()) {
                    String desc = cleanDesc(mdesc.group(1));
                    if (desc.length() > 0) n.desc = desc;
                }
            }
        }
    }

    /** Avisos/alertas oficiales de met.gov.kw: nivel (banner), ícono, fenómeno, descripción y tabla de datos. */
    static void loadMetAlerts(Now n, String lang) throws Exception {
        String body = post(MET + "updater.php", "link=" + URLEncoder.encode("alerts/alerts_" + lang + ".php", "UTF-8"), 10000);
        String s = decodeHtml(body);
        String low = s.toLowerCase(Locale.US);
        if (low.contains("no weather alerts") || low.contains("no alerts")
                || s.contains("لا يوجد تحذير") || s.contains("لايوجد تحذير")
                || s.contains("لا يوجد تنويه") || s.contains("لايوجد تنويه")) return;
        Matcher rows = Pattern.compile("(?is)<div\\s+class=['\"]row\\b[^>]*>").matcher(s);
        List<Integer> starts = new ArrayList<Integer>();
        while (rows.find()) starts.add(rows.start());
        starts.add(s.length());
        Alert cur = null;
        for (int i = 0; i + 1 < starts.size(); i++) {
            int a = starts.get(i), b = starts.get(i + 1);
            String blk = s.substring(a, b);
            String open = s.substring(a, Math.min(b, a + 300));
            if (blk.contains("<table")) {
                if (cur == null) cur = new Alert();
                Matcher tr = Pattern.compile("(?is)<tr[^>]*>(.*?)</tr>").matcher(blk);
                while (tr.find()) {
                    String row = tr.group(1);
                    Matcher m = Pattern.compile("(?is)<th[^>]*>(.*?)</th>").matcher(row);
                    String th = m.find() ? textOf(m.group(1)) : "";
                    m = Pattern.compile("(?is)<td[^>]*>(.*?)</td>").matcher(row);
                    String td = m.find() ? textOf(m.group(1)) : "";
                    if (th.length() == 0 && td.length() == 0) continue;
                    cur.fields.add(new String[]{th, td});
                }
            } else if (open.contains("background-color")) {
                if (cur != null && !cur.isEmpty()) { n.alerts.add(cur); cur = null; }
                if (cur == null) cur = new Alert();
                cur.level = textOf(blk);
                Matcher mc = Pattern.compile("(?i)background-color\\s*:\\s*#([0-9a-fA-F]{3,8})").matcher(blk);
                if (mc.find()) {
                    try {
                        String hx = mc.group(1);
                        if (hx.length() == 3) hx = "" + hx.charAt(0) + hx.charAt(0) + hx.charAt(1) + hx.charAt(1) + hx.charAt(2) + hx.charAt(2);
                        if (hx.length() >= 6) cur.color = 0xFF000000 | (int) Long.parseLong(hx.substring(0, 6), 16);
                    } catch (Throwable ignored) { }
                }
            } else {
                Matcher md = Pattern.compile("(?is)<div[^>]*class=['\"]col-xs-12['\"][^>]*>(.*?)</div>").matcher(blk);
                if (md.find()) {
                    if (cur == null) cur = new Alert();
                    String d = md.group(1);
                    Matcher mi = Pattern.compile("(?is)<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"]").matcher(d);
                    if (mi.find()) {
                        String u = mi.group(1);
                        int sl = Math.max(u.lastIndexOf('/'), u.lastIndexOf('\\'));
                        String fn = u.substring(sl + 1);
                        fn = fn.replaceAll("(?i)\\.(png|jpe?g|gif|webp)$", "").replaceAll("_\\d+x\\d+$", "");
                        cur.icon = fn;
                    }
                    Matcher mb = Pattern.compile("(?is)<b[^>]*>(.*?)</b>").matcher(d);
                    if (mb.find()) { cur.kind = textOf(mb.group(1)); cur.text = textOf(d.substring(mb.end())); }
                    else cur.text = textOf(d);
                }
            }
        }
        if (cur != null && !cur.isEmpty()) n.alerts.add(cur);
    }

    /** Código de ícono de met.gov.kw → código WMO de la app (401 = polvo; -1 = desconocido). */
    static int metCode(int ic) {
        switch (ic) {
            case 1: return 0;
            case 2: case 51: return 2;
            case 9: return 3;
            case 3: case 11: case 43: case 53: return 95;
            case 12: return 401;
            case 13: case 36: case 37: case 60: case 62: return 45;
            case 23: case 33: case 55: return 61;
            case 29: case 46: return 71;
            case 50: return 0;
            default: return -1;
        }
    }

    /** Texto del pronóstico oficial: párrafos (las notas al pie y la línea de mínima/máxima se quitan). */
    static String cleanDesc(String raw) {
        String s = raw.replaceAll("(?is)<small>.*?</small>", "");
        s = s.replaceAll("(?i)(<br\\s*/?>\\s*){2,}", "\n");
        s = s.replaceAll("(?i)<br\\s*/?>", " ");
        s = s.replaceAll("<[^>]+>", "");
        s = s.replace('\u00a0', ' ');
        String[] lines = s.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i].replaceAll("\\s+", " ").trim();
            if (ln.length() == 0) continue;
            if (ln.startsWith("*")) continue;
            if (ln.matches(".*(Minimum Expected|Maximum Recorded|الصغرى المتوقعة|العظمى المسجلة).*")) continue;
            if (sb.length() > 0) sb.append("\n");
            sb.append(ln);
        }
        return sb.toString();
    }

    static String textOf(String h) {
        if (h == null) return "";
        String s = h.replaceAll("(?i)<br\\s*/?>", " ");
        s = s.replaceAll("<[^>]+>", " ");
        s = s.replace('\u00a0', ' ');
        return s.replaceAll("\\s+", " ").trim();
    }

    static String str(JSONObject j, String k) {
        if (!j.has(k) || j.isNull(k)) return "";
        String v = j.optString(k, "");
        return v == null || "null".equals(v) ? "" : v;
    }

    static double num(String s, double def) {
        if (s == null) return def;
        s = s.trim();
        if (s.length() == 0 || "-".equals(s)) return def;
        Matcher m = Pattern.compile("-?\\d+(\\.\\d+)?").matcher(s);
        if (!m.find()) return def;
        try { return Double.parseDouble(m.group()); } catch (Throwable e) { return def; }
    }

    /** Entidades HTML (&#1580; etc., las usa la web oficial en árabe) → texto. */
    static String decodeHtml(String s) {
        if (s == null || s.indexOf('&') < 0) return s;
        StringBuilder sb = new StringBuilder(s.length());
        int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '&') {
                int semi = s.indexOf(';', i);
                if (semi > i && semi - i <= 10) {
                    String e = s.substring(i + 1, semi);
                    int code = -1;
                    try {
                        if (e.startsWith("#x") || e.startsWith("#X")) code = Integer.parseInt(e.substring(2), 16);
                        else if (e.startsWith("#")) code = Integer.parseInt(e.substring(1));
                    } catch (Throwable ignored) { }
                    if (code > 0 && code <= 0x10FFFF) { sb.appendCodePoint(code); i = semi + 1; continue; }
                    if ("nbsp".equals(e)) { sb.append(' '); i = semi + 1; continue; }
                    if ("amp".equals(e)) { sb.append('&'); i = semi + 1; continue; }
                    if ("lt".equals(e)) { sb.append('<'); i = semi + 1; continue; }
                    if ("gt".equals(e)) { sb.append('>'); i = semi + 1; continue; }
                    if ("quot".equals(e)) { sb.append('"'); i = semi + 1; continue; }
                    if ("deg".equals(e)) { sb.append('°'); i = semi + 1; continue; }
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    static void saveMet(Context c, Now n, double lat, double lon, boolean f) {
        try {
            JSONObject w = new JSONObject();
            w.put("at", System.currentTimeMillis());
            w.put("lat", lat);
            w.put("lon", lon);
            w.put("f", f);
            JSONObject d = new JSONObject();
            d.put("temp", n.temp);
            d.put("code", n.code);
            d.put("day", n.day);
            d.put("unit", n.unit);
            d.put("windUnit", n.windUnit);
            if (!Double.isNaN(n.feels)) d.put("feels", n.feels);
            if (!Double.isNaN(n.wind)) d.put("wind", n.wind);
            d.put("humidity", n.humidity);
            if (n.station != null) d.put("station", n.station);
            if (n.desc != null) d.put("desc", n.desc);
            JSONArray al = new JSONArray();
            for (int i = 0; i < n.alerts.size(); i++) {
                Alert x = n.alerts.get(i);
                JSONObject o = new JSONObject();
                if (x.level != null) o.put("level", x.level);
                if (x.kind != null) o.put("kind", x.kind);
                if (x.text != null) o.put("text", x.text);
                if (x.icon != null) o.put("icon", x.icon);
                if (x.color != 0) o.put("color", x.color);
                JSONArray fs = new JSONArray();
                for (int k = 0; k < x.fields.size(); k++) {
                    fs.put(new JSONArray().put(x.fields.get(k)[0]).put(x.fields.get(k)[1]));
                }
                if (fs.length() > 0) o.put("fields", fs);
                al.put(o);
            }
            d.put("alerts", al);
            JSONArray ds = new JSONArray();
            for (int i = 0; i < n.days.size(); i++) {
                Day x = n.days.get(i);
                JSONObject o = new JSONObject();
                o.put("date", x.date);
                o.put("hi", x.hi);
                o.put("lo", x.lo);
                o.put("code", x.code);
                o.put("rain", x.rain);
                ds.put(o);
            }
            d.put("days", ds);
            w.put("data", d);
            java.io.FileOutputStream o = c.openFileOutput(MET_CACHE, 0);
            try { o.write(w.toString().getBytes("UTF-8")); } finally { o.close(); }
        } catch (Throwable ignored) { }
    }

    static Now fromMetCache(Context c, double lat, double lon, boolean f) {
        try {
            java.io.FileInputStream in = c.openFileInput(MET_CACHE);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            try { byte[] b = new byte[8192]; int r; while ((r = in.read(b)) > 0) bo.write(b, 0, r); } finally { in.close(); }
            JSONObject w = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            long at = w.getLong("at"), now = System.currentTimeMillis();
            if (now < at || now - at > CACHE_MAX_MS) return null;
            if (w.optBoolean("f", false) != f) return null;
            if (Math.abs(w.getDouble("lat") - lat) > 1 || Math.abs(w.getDouble("lon") - lon) > 1) return null;
            JSONObject d = w.getJSONObject("data");
            Now n = new Now();
            n.src = "met";
            n.temp = d.getDouble("temp");
            n.code = d.optInt("code", -1);
            n.day = d.optBoolean("day", true);
            n.unit = d.optString("unit", f ? "F" : "C");
            n.windUnit = d.optString("windUnit", f ? "mph" : "km/h");
            n.feels = d.optDouble("feels", Double.NaN);
            n.wind = d.optDouble("wind", Double.NaN);
            n.humidity = d.optInt("humidity", -1);
            if (d.has("station") && !d.isNull("station")) n.station = d.optString("station", null);
            if (d.has("desc") && !d.isNull("desc")) n.desc = d.optString("desc", null);
            if (n.desc != null && n.desc.length() == 0) n.desc = null;
            JSONArray al = d.optJSONArray("alerts");
            if (al != null) for (int i = 0; i < al.length(); i++) {
                Object o = al.opt(i);
                if (o instanceof String) {
                    String s = (String) o;
                    if (s.length() > 0) { Alert a = new Alert(); a.text = s; n.alerts.add(a); }
                } else if (o instanceof JSONObject) {
                    JSONObject ao = (JSONObject) o;
                    Alert a = new Alert();
                    a.level = ao.optString("level", "");
                    a.kind = ao.optString("kind", "");
                    a.text = ao.optString("text", "");
                    a.icon = ao.optString("icon", "");
                    a.color = ao.optInt("color", 0);
                    JSONArray fs = ao.optJSONArray("fields");
                    if (fs != null) for (int k = 0; k < fs.length(); k++) {
                        JSONArray fa = fs.optJSONArray(k);
                        if (fa != null && fa.length() >= 2) a.fields.add(new String[]{fa.optString(0, ""), fa.optString(1, "")});
                    }
                    if (!a.isEmpty()) n.alerts.add(a);
                }
            }
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
            String today = fmt.format(new java.util.Date());
            JSONArray ds = d.optJSONArray("days");
            if (ds != null) for (int i = 0; i < ds.length(); i++) {
                JSONObject o = ds.getJSONObject(i);
                Day x = new Day();
                x.date = o.optString("date", "");
                if (x.date.length() > 0 && x.date.compareTo(today) < 0) continue;
                x.hi = o.optDouble("hi", 0);
                x.lo = o.optDouble("lo", 0);
                x.code = o.optInt("code", -1);
                x.rain = o.optInt("rain", -1);
                n.days.add(x);
            }
            n.cachedAt = at;
            return n;
        } catch (Throwable e) {
            return null;
        }
    }

    /** Coordenada para la URL: 4 decimales por https; 1 decimal (~10 km) si la conexión va sin cifrar. */
    static String coord(double v, boolean plain) {
        return String.format(Locale.US, plain ? "%.1f" : "%.4f", v);
    }

    /** Ciudad: la escrita por el usuario, la guardada para esa zona, Geocoder o BigDataCloud. */
    static String city(Context c, double lat, double lon) {
        SharedPreferences p = c.getSharedPreferences("launcher", 0);
        String manual = p.getString("city_manual", "").trim();
        if (manual.length() > 0) return manual;
        String key = String.format(Locale.US, "%.2f,%.2f", lat, lon);
        if (key.equals(p.getString("city_key", ""))) return p.getString("city_name", null);
        String name = null;
        try {
            if (Geocoder.isPresent()) {
                List<Address> a = new Geocoder(c, new Locale(I18n.lang)).getFromLocation(lat, lon, 1);
                if (a != null && !a.isEmpty()) {
                    name = a.get(0).getLocality();
                    if (name == null) name = a.get(0).getSubAdminArea();
                }
            }
        } catch (Throwable ignored) { }
        if (name == null) {
            for (String scheme : Canal.PLAY ? new String[]{"https://"} : new String[]{"https://", "http://"}) {   // Play (Android 6+): solo cifrado
                boolean plain = scheme.startsWith("http:");
                String q = String.format(Locale.US,
                        "api.bigdatacloud.net/data/reverse-geocode-client?latitude=%s&longitude=%s&localityLanguage=%s",
                        coord(lat, plain), coord(lon, plain), I18n.lang);
                try {
                    JSONObject o = new JSONObject(new String(Net.get(scheme + q, 8000), "UTF-8"));
                    name = o.optString("city", "");
                    if (name.length() == 0) name = o.optString("locality", "");
                    if (name.length() == 0) name = null;
                    if (name != null) break;
                } catch (Throwable ignored) { }
            }
        }
        if (name != null) p.edit().putString("city_key", key).putString("city_name", name).apply();
        return name;
    }

    /** Código WMO → ícono. */
    public static String icon(int code, boolean day) {
        if (code == 401) return "dehaze";   // polvo (met.gov.kw)
        if (code == 0) return day ? "wb_sunny" : "nights_stay";
        if (code <= 2) return day ? "filter_drama" : "nights_stay";
        if (code == 3) return "cloud";
        if (code == 45 || code == 48) return "dehaze";
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return "umbrella";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "ac_unit";
        if (code >= 95) return "thunderstorm";
        return "cloud";
    }

    public static String describe(int code) {
        if (code == 401) return "Dust";
        if (code == 0) return "Clear sky";
        if (code <= 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle";
        if ((code >= 61 && code <= 67) || (code >= 80 && code <= 82)) return "Rain";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "Snow";
        if (code >= 95) return "Storm";
        return "";
    }
}
