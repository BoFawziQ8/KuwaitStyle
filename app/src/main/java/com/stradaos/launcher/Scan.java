package com.stradaos.launcher;

import java.util.Locale;

/**
 * «Escanear todo lo que entrega el auto»: arma un informe de texto con todo lo que el auto responde por el escáner.
 *
 * - Escáner, protocolo, voltaje, VIN y número de calibración.
 * - Cada PID estándar del modo 01 que el auto dice tener, con su nombre, los bytes crudos y el valor si se conoce.
 * - PIDs de información del modo 09.
 * - Lecturas propias de la marca (Hyundai/Kia y otras): servicio 21 (01–0F) y algunos 22 a los computadores
 *   7E0 (motor) y 7E1 (caja), que es donde suelen estar datos como la temperatura del aceite de la caja. Se guardan
 *   los bytes crudos para compararlos con lo que muestra Torque.
 *
 * Solo usa servicios de lectura (01, 09, 21, 22): nunca escribe, borra ni abre sesiones de diagnóstico.
 */
public class Scan {

    public interface Progress { void on(String step); }

    /** Nombres de los PIDs del modo 01 (SAE J1979). */
    private static final String[][] NAMES = {
        {"01", "Check-engine light and monitor status"}, {"03", "Fuel system status"},
        {"04", "Engine load (%)"}, {"05", "Coolant temperature (°C)"},
        {"06", "Short-term fuel trim, bank 1 (%)"}, {"07", "Long-term fuel trim, bank 1 (%)"},
        {"08", "Short-term fuel trim, bank 2 (%)"}, {"09", "Long-term fuel trim, bank 2 (%)"},
        {"0A", "Fuel pressure (kPa)"}, {"0B", "Intake manifold pressure MAP (kPa)"},
        {"0C", "RPM"}, {"0D", "Speed (km/h)"}, {"0E", "Ignition timing advance (°)"},
        {"0F", "Intake air temperature (°C)"}, {"10", "MAF air flow (g/s)"},
        {"11", "Throttle position (%)"}, {"12", "Secondary air"}, {"13", "Oxygen sensors present"},
        {"14", "Oxygen sensor 1 (bank 1)"}, {"15", "Oxygen sensor 2 (bank 1)"},
        {"16", "Oxygen sensor 3"}, {"17", "Oxygen sensor 4"}, {"1C", "Vehicle OBD standard"},
        {"1F", "Time since engine start (s)"}, {"21", "Distance with check-engine light on (km)"},
        {"23", "Fuel rail pressure (kPa)"}, {"24", "Wideband oxygen sensor 1"},
        {"2C", "Commanded EGR (%)"}, {"2E", "Commanded EVAP purge (%)"}, {"2F", "Fuel level (%)"},
        {"30", "Warm-ups since codes were cleared"}, {"31", "Distance since codes were cleared (km)"},
        {"32", "EVAP vapor pressure (Pa)"}, {"33", "Barometric pressure (kPa)"},
        {"34", "Wideband oxygen sensor 1 (current)"}, {"3C", "Catalyst temperature, bank 1 (°C)"},
        {"3E", "Catalyst temperature, bank 1 sensor 2 (°C)"}, {"41", "Monitor status this drive cycle"},
        {"42", "Control module voltage (V)"}, {"43", "Absolute load (%)"}, {"44", "Commanded air/fuel ratio"},
        {"45", "Relative throttle position (%)"}, {"46", "Ambient air temperature (°C)"},
        {"47", "Absolute throttle position B (%)"}, {"49", "Accelerator pedal position D (%)"},
        {"4A", "Accelerator pedal position E (%)"}, {"4C", "Commanded throttle (%)"},
        {"4D", "Time with check-engine light on (min)"}, {"4E", "Time since codes were cleared (min)"},
        {"51", "Fuel type"}, {"52", "Ethanol percentage (%)"},
        {"55", "Short-term secondary O2 sensor trim, bank 1 (%)"},
        {"56", "Long-term secondary O2 sensor trim, bank 1 (%)"},
        {"5A", "Relative pedal position (%)"},
        {"5B", "Hybrid battery (%)"}, {"5C", "Engine oil temperature (°C)"},
        {"5D", "Fuel injection timing (°)"}, {"5E", "Fuel consumption (L/h)"},
        {"61", "Driver demand torque (%)"}, {"62", "Actual engine torque (%)"}, {"63", "Reference engine torque (Nm)"},
        {"A6", "Odometer (km)"},
    };

    static String name(int pid) {
        String k = String.format(Locale.US, "%02X", pid);
        for (String[] n : NAMES) if (n[0].equals(k)) return n[1];
        return "PID " + k;
    }

    /** Valor legible de los PIDs más comunes (null = solo bytes crudos). */
    static String value(int pid, byte[] b) {
        if (b == null || b.length == 0) return null;
        int a = b[0] & 0xFF, c = b.length > 1 ? b[1] & 0xFF : 0;
        switch (pid) {
            case 0x01: return I18n.t((a & 0x80) != 0 ? "light on" : "light off") + ", " + ((a & 0x7F) == 1 ? I18n.t("1 code") : I18n.f("%d codes", a & 0x7F));
            case 0x04: case 0x11: case 0x2C: case 0x2E: case 0x2F: case 0x45: case 0x47: case 0x49: case 0x4A: case 0x4C: case 0x52: case 0x5A: case 0x5B:
                return fmt(a * 100f / 255f) + " %";
            case 0x05: case 0x0F: case 0x46: case 0x5C: return (a - 40) + " °C";
            case 0x06: case 0x07: case 0x08: case 0x09: return fmt((a - 128) * 100f / 128f) + " %";
            case 0x0A: return (a * 3) + " kPa";
            case 0x0B: case 0x33: return a + " kPa";
            case 0x0C: return fmt((a * 256 + c) / 4f) + " rpm";
            case 0x0D: return a + " km/h";
            case 0x0E: return fmt(a / 2f - 64) + " °";
            case 0x10: return fmt((a * 256 + c) / 100f) + " g/s";
            case 0x1F: return (a * 256 + c) + " s";
            case 0x21: case 0x31: return (a * 256 + c) + " km";
            case 0x23: return ((a * 256 + c) * 10) + " kPa";
            case 0x30: return a + "";
            case 0x3C: case 0x3E: return fmt((a * 256 + c) / 10f - 40) + " °C";
            case 0x41: return String.format(Locale.US, "%02X %02X %02X %02X", a, c, b.length > 2 ? b[2] & 0xFF : 0, b.length > 3 ? b[3] & 0xFF : 0);
            case 0x42: return fmt((a * 256 + c) / 1000f) + " V";
            case 0x43: return fmt((a * 256 + c) * 100f / 255f) + " %";
            case 0x4D: case 0x4E: return (a * 256 + c) + " min";
            case 0x55: case 0x56: return fmt((a - 128) * 100f / 128f) + " %";
            case 0x5E: return fmt((a * 256 + c) / 20f) + " L/h";
            case 0x03: return a == 1 ? I18n.t("open loop (cold engine)") : a == 2 ? I18n.t("closed loop (normal)") : a == 4 ? I18n.t("open loop (load or engine braking)")
                : a == 8 ? I18n.t("open loop due to a fault") : a == 16 ? I18n.t("closed loop with a sensor fault") : I18n.t("code") + " " + a;
            case 0x14: case 0x15: case 0x16: case 0x17: return fmt(a / 200f) + " V";
            case 0x1C: return a == 1 ? "OBD-II (California)" : a == 2 ? "OBD (EPA)" : a == 3 ? I18n.t("OBD and OBD-II") : a == 6 ? I18n.t("EOBD (Europe)")
                : a == 7 ? I18n.t("EOBD and OBD-II") : a == 9 ? I18n.t("EOBD, OBD and OBD-II") : a == 13 ? I18n.t("JOBD (Japan)") : I18n.t("type") + " " + a;
            case 0x44: return fmt((a * 256 + c) / 32768f) + " λ";
            default: return null;
        }
    }

    /**
     * Monitores de emisiones del PID 01 (motor bencinero): cuáles tiene el auto y si ya terminaron su prueba.
     * Sirve para saber si pasará la revisión técnica y si se borraron los códigos hace poco.
     */
    static String readiness(byte[] st) {
        if (st == null || st.length < 4) return null;
        int b = st[1] & 0xFF, c = st[2] & 0xFF, d = st[3] & 0xFF;
        StringBuilder r = new StringBuilder();
        String[] cont = {"Misfire", "Fuel system", "Components"};
        for (int i = 0; i < 3; i++) if ((b & (1 << i)) != 0)
            r.append((b & (0x10 << i)) != 0 ? "✗ " : "✓ ").append(I18n.t(cont[i])).append('\n');
        String[] spark = {"Catalyst", "Heated catalyst", "Fuel vapor (EVAP)", "Secondary air",
            "Air conditioning", "Oxygen sensors", "Oxygen sensor heater", "Exhaust gas recirculation (EGR)"};
        if ((b & 0x08) == 0) for (int i = 0; i < 8; i++) if ((c & (1 << i)) != 0)
            r.append((d & (1 << i)) != 0 ? "✗ " : "✓ ").append(I18n.t(spark[i])).append('\n');
        return r.toString().trim();
    }

    private static String fmt(float v) { return String.format(Locale.US, "%.1f", v); }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format(Locale.US, "%02X ", x & 0xFF));
        return s.toString().trim();
    }

    /** Recorre todo y devuelve el informe. Tarda entre 20 s y 2 min según el auto. */
    static String run(Elm elm, Progress p) throws java.io.IOException {
        StringBuilder r = new StringBuilder();
        // 2.47 (Reddit): el informe sale en el idioma elegido en StradaOS (antes, siempre en español)
        r.append(I18n.t("StradaOS OBD-II report")).append(" · ")
            .append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new java.util.Date())).append('\n');
        r.append(I18n.t("Scanner")).append(": ").append(elm.version).append('\n');
        r.append(I18n.t("Protocol")).append(": ").append(elm.protocol).append(elm.can ? " (CAN)" : "").append('\n');
        r.append(I18n.t("Voltage at the connector")).append(": ").append(elm.cmd("ATRV", 1500)).append('\n');
        String vin = null;
        try { vin = elm.vin(); } catch (Throwable ignored) { }
        r.append("VIN: ").append(vin != null ? vin : I18n.t("the car doesn't provide it")).append("\n\n");

        // ── modo 01: datos en vivo estándar ──
        p.on("Standard data (mode 01)…");
        r.append("== ").append(I18n.t("Standard data your car provides (mode 01)")).append(" ==\n");
        int n = 0;
        for (int pid = 1; pid <= 0xE0; pid++) {
            if (pid % 0x20 == 0 || !elm.supports(pid)) continue;    // 20, 40… solo dicen qué PIDs hay
            p.on("Modo 01 · PID " + String.format(Locale.US, "%02X", pid));
            byte[] b = elm.pid(pid);
            String v = value(pid, b);
            r.append(String.format(Locale.US, "01%02X  ", pid)).append(I18n.t(name(pid))).append(": ")
                .append(b == null ? I18n.t("no response") : (v != null ? v + "   [" + hex(b) + "]" : "[" + hex(b) + "]")).append('\n');
            n++;
        }
        r.append(I18n.f("%d standard data items.", n)).append("\n\n");
        String rd = readiness(elm.pid(0x01));
        if (rd != null) r.append("== ").append(I18n.t("Emission monitors (✓ ready, ✗ incomplete)")).append(" ==\n").append(rd).append("\n\n");

        // ── modo 09: información del vehículo ──
        p.on("Vehicle information (mode 09)…");
        r.append("== ").append(I18n.t("Information (mode 09)")).append(" ==\n");
        String m9 = clean(elm.cmd("0900", 3000));
        r.append("0900 ").append(I18n.t("Available PIDs")).append(": ").append(m9.contains("NODATA") ? I18n.t("the car doesn't provide it") : m9).append('\n');
        r.append("0904 ").append(I18n.t("Calibration")).append(": ").append(ascii(elm.cmd("0904", 4000))).append('\n');
        r.append("090A ").append(I18n.t("ECU name")).append(": ").append(ascii(elm.cmd("090A", 4000))).append("\n\n");

        // ── datos propios de la marca ──
        r.append("== ").append(I18n.t("Manufacturer-specific data (raw)")).append(" ==\n");
        r.append(I18n.t("To find a value (for example the transmission oil temperature), compare these bytes with what Torque shows.")).append('\n');
        String[][] heads = {{"7E0", "engine"}, {"7E1", "automatic transmission"}};
        if (elm.can) {
            for (String[] h : heads) {
                elm.cmd("ATSH" + h[0], 1500);
                for (int lid = 1; lid <= 0x0F; lid++) probe(elm, p, r, h, String.format(Locale.US, "21%02X", lid));
                for (String did : new String[]{"220100", "220101", "220102", "221E1C", "22E001", "22E002"}) probe(elm, p, r, h, did);
            }
            elm.cmd("ATSH7DF", 1500);             // de vuelta a la consulta general
        } else {
            r.append(I18n.t("(The car doesn't use CAN: these readings aren't tried with this protocol.)")).append('\n');
        }
        return r.toString();
    }

    private static void probe(Elm elm, Progress p, StringBuilder r, String[] h, String cmd) throws java.io.IOException {
        p.on(h[0] + " · " + cmd);
        String resp = elm.cmd(cmd, 2000);
        String c = clean(resp);
        if (c.length() == 0 || c.contains("NODATA") || c.contains("ERROR") || c.contains("?") || c.startsWith("7F")) return;   // 7F = no lo soporta
        r.append(h[0]).append(" (").append(I18n.t(h[1])).append(") ").append(cmd).append(": ").append(c).append('\n');
    }

    private static String clean(String s) { return s.replace("\r", " | ").replaceAll("\\s+\\|\\s*$", "").trim(); }

    /** Respuesta del modo 09 con texto (calibración, nombre): deja solo letras y números. */
    private static String ascii(String resp) {
        if (resp.contains("NODATA")) return I18n.t("the car doesn't provide it");
        StringBuilder out = new StringBuilder();
        for (String line : resp.split("[\r\n]+")) {
            String l = (line.indexOf(':') > 0 ? line.substring(line.indexOf(':') + 1) : line).replaceAll("[^0-9A-F]", "");
            if (l.startsWith("49")) l = l.length() >= 6 ? l.substring(6) : "";
            for (int i = 0; i + 2 <= l.length(); i += 2) {
                int ch = Integer.parseInt(l.substring(i, i + 2), 16);
                if (ch >= 0x20 && ch < 0x7F) out.append((char) ch);
            }
        }
        String s = out.toString().trim();
        return s.length() > 0 ? s : clean(resp);
    }
}
