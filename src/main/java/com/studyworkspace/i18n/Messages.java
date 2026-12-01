package com.studyworkspace.i18n;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import com.studyworkspace.config.AppConfig;

public final class Messages {
    private static final Properties EN_TO_VI = new Properties();
    private static final Properties VI_TO_EN = new Properties();

    static {
        try (InputStream in = Messages.class.getResourceAsStream("/i18n/messages_vi.properties")) {
            if (in != null) {
                try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    EN_TO_VI.load(reader);
                }
                for (String key : EN_TO_VI.stringPropertyNames()) {
                    VI_TO_EN.setProperty(EN_TO_VI.getProperty(key), key);
                }
            }
        } catch (Exception e) {
            System.err.println("Cannot load language pack: " + e.getMessage());
        }
    }

    private Messages() {
    }

    public static String tr(String value) {
        if (value == null) {
            return null;
        }
        if (isVietnamese()) {
            return EN_TO_VI.getProperty(value, value);
        }
        return VI_TO_EN.getProperty(value, value);
    }

    public static boolean isVietnamese() {
        return !"English".equalsIgnoreCase(AppConfig.getLanguage());
    }

    public static String language() {
        return isVietnamese() ? "Vietnamese" : "English";
    }
}
