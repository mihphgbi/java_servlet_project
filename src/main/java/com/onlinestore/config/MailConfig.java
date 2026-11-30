package com.onlinestore.config;

public record MailConfig(
        String host,
        int port,
        String username,
        String password,
        String fromEmail,
        String fromName,
        boolean startTls,
        boolean ssl,
        String applicationBaseUrl
) {
    private static final int DEFAULT_SMTP_PORT = 587;
    private static final String DEFAULT_APPLICATION_BASE_URL =
            "http://localhost:8080/online-sales-manager";

    public static MailConfig fromEnvironment() {
        return new MailConfig(
                readSetting("smtp.host", "SMTP_HOST", ""),
                readPositiveInt("smtp.port", "SMTP_PORT", DEFAULT_SMTP_PORT),
                readSetting("smtp.username", "SMTP_USERNAME", ""),
                readSetting("smtp.password", "SMTP_PASSWORD", ""),
                readSetting("smtp.from.email", "SMTP_FROM_EMAIL", ""),
                readSetting("smtp.from.name", "SMTP_FROM_NAME", "Serein"),
                readBoolean("smtp.starttls", "SMTP_STARTTLS", true),
                readBoolean("smtp.ssl", "SMTP_SSL", false),
                normalizeBaseUrl(readSetting(
                        "app.baseUrl",
                        "APP_BASE_URL",
                        DEFAULT_APPLICATION_BASE_URL
                ))
        );
    }

    public boolean isConfigured() {
        return !host.isBlank() && !fromEmail.isBlank();
    }

    private static String readSetting(
            String systemProperty,
            String environmentVariable,
            String defaultValue
    ) {
        String value = System.getProperty(systemProperty);
        if (value == null || value.isBlank()) {
            value = System.getenv(environmentVariable);
        }
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    private static int readPositiveInt(
            String systemProperty,
            String environmentVariable,
            int defaultValue
    ) {
        try {
            int value = Integer.parseInt(readSetting(
                    systemProperty,
                    environmentVariable,
                    Integer.toString(defaultValue)
            ));
            return value > 0 && value <= 65_535 ? value : defaultValue;
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static boolean readBoolean(
            String systemProperty,
            String environmentVariable,
            boolean defaultValue
    ) {
        String value = readSetting(
                systemProperty,
                environmentVariable,
                Boolean.toString(defaultValue)
        );
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    private static String normalizeBaseUrl(String value) {
        String normalized = value.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
