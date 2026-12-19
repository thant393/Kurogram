/*
 * Pill Stack for Kurogram: small value pills inside the chat list search bar.
 * The idea and the exchange rate source (api.coinbase.com) follow exteraGram's Pill Stack
 * (https://github.com/exteraSquad/exteraGram, GPL v3 or later with ADDITIONAL_TERMS.md);
 * this is an independent, smaller implementation.
 */
package tw.kurocore.kurogram.pillstack;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import tw.kurocore.kurogram.KuroConfig;

/** Pill ids, their text and the background loading of their values. */
public final class PillStack {

    public static final String CACHE = "cache";
    public static final String PROXY = "proxy";
    public static final String TON = "ton";
    public static final String BTC = "btc";
    public static final String USD = "usd";
    public static final String[] ALL = {CACHE, PROXY, TON, BTC, USD};

    private static final long RATES_TTL_MS = 5 * 60 * 1000L;

    private static volatile Map<String, Double> rates;
    private static volatile long ratesTime;
    private static volatile boolean ratesLoading;
    private static volatile long cacheSize = -1;
    private static volatile long cacheTime;

    private PillStack() {
    }

    public static List<String> enabled() {
        final ArrayList<String> result = new ArrayList<>();
        final String csv = KuroConfig.pillStack;
        if (csv == null || csv.isEmpty()) {
            return result;
        }
        for (String id : csv.split(",")) {
            for (String known : ALL) {
                if (known.equals(id) && !result.contains(id)) {
                    result.add(id);
                }
            }
        }
        return result;
    }

    public static String title(String id) {
        switch (id) {
            case CACHE:
                return LocaleController.getString(R.string.PillCache);
            case PROXY:
                return LocaleController.getString(R.string.PillProxy);
            case TON:
                return LocaleController.getString(R.string.PillTon);
            case BTC:
                return LocaleController.getString(R.string.PillBtc);
            default:
                return LocaleController.getString(R.string.PillUsd);
        }
    }

    /** The text a pill shows right now; it starts loading what is missing and calls onChanged when it arrives. */
    public static String text(String id, Runnable onChanged) {
        switch (id) {
            case CACHE:
                loadCache(onChanged);
                return cacheSize < 0 ? "…" : AndroidUtilities.formatFileSize(cacheSize);
            case PROXY:
                return proxyText();
            default:
                loadRates(onChanged);
                return rateText(id);
        }
    }

    private static String proxyText() {
        if (!SharedConfig.isProxyEnabled() || SharedConfig.currentProxy == null) {
            return LocaleController.getString(R.string.PillProxyOff);
        }
        final SharedConfig.ProxyInfo proxy = SharedConfig.currentProxy;
        if (proxy.ping > 0) {
            return proxy.ping + " ms";
        }
        return proxy.settings.getAddress();
    }

    private static String rateText(String id) {
        final Map<String, Double> map = rates;
        if (map == null) {
            return "…";
        }
        try {
            switch (id) {
                case BTC: {
                    final Double rate = map.get("BTC");
                    return rate == null || rate == 0 ? "–" : "$" + String.format(Locale.US, "%,.0f", 1 / rate);
                }
                case TON: {
                    final Double rate = map.get("TON");
                    return rate == null || rate == 0 ? "–" : "$" + String.format(Locale.US, "%.2f", 1 / rate);
                }
                default: {
                    final String code = Currency.getInstance(Locale.getDefault()).getCurrencyCode();
                    final Double rate = map.get(code);
                    return rate == null ? "–" : String.format(Locale.US, "%,.2f", rate) + " " + code;
                }
            }
        } catch (Exception e) {
            return "–";
        }
    }

    private static void loadRates(Runnable onChanged) {
        if (ratesLoading || (rates != null && System.currentTimeMillis() - ratesTime < RATES_TTL_MS)) {
            return;
        }
        ratesLoading = true;
        Utilities.globalQueue.postRunnable(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL("https://api.coinbase.com/v2/exchange-rates?currency=USD").openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                final StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        body.append(line);
                    }
                }
                final JSONObject json = new JSONObject(body.toString()).getJSONObject("data").getJSONObject("rates");
                final HashMap<String, Double> parsed = new HashMap<>();
                for (java.util.Iterator<String> it = json.keys(); it.hasNext(); ) {
                    final String key = it.next();
                    parsed.put(key, json.optDouble(key));
                }
                rates = parsed;
                ratesTime = System.currentTimeMillis();
            } catch (Exception ignore) {
                // keeps the old value, or the dots when there never was one
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
                ratesLoading = false;
            }
            AndroidUtilities.runOnUIThread(onChanged);
        });
    }

    private static void loadCache(Runnable onChanged) {
        if (cacheSize >= 0 && System.currentTimeMillis() - cacheTime < 60 * 1000L) {
            return;
        }
        cacheTime = System.currentTimeMillis();
        Utilities.globalQueue.postRunnable(() -> {
            long total = 0;
            final int[] types = {FileLoader.MEDIA_DIR_CACHE, FileLoader.MEDIA_DIR_IMAGE, FileLoader.MEDIA_DIR_DOCUMENT, FileLoader.MEDIA_DIR_VIDEO, FileLoader.MEDIA_DIR_AUDIO};
            for (int type : types) {
                try {
                    final File dir = FileLoader.checkDirectory(type);
                    if (dir != null) {
                        total += directorySize(dir, 0);
                    }
                } catch (Exception ignore) {
                }
            }
            cacheSize = total;
            AndroidUtilities.runOnUIThread(onChanged);
        });
    }

    private static long directorySize(File file, int depth) {
        if (file == null || depth > 6) {
            return 0;
        }
        if (file.isFile()) {
            return file.length();
        }
        long size = 0;
        final File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                size += directorySize(child, depth + 1);
            }
        }
        return size;
    }
}
