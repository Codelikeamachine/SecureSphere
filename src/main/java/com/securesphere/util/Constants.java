package com.securesphere.util;

public class Constants {
    // Severity Levels
    public static final String SEVERITY_LOW = "low";
    public static final String SEVERITY_MEDIUM = "medium";
    public static final String SEVERITY_HIGH = "high";
    public static final String SEVERITY_CRITICAL = "critical";
    public static final String SEVERITY_UNKNOWN = "Unknown";

    // Status Values
    public static final String STATUS_UNVERIFIED = "Unverified";
    public static final String STATUS_VERIFIED = "Verified";
    public static final String STATUS_RESOLVED = "Resolved";
    public static final String STATUS_OPEN = "Open";

    // Sources
    public static final String SOURCE_NVD = "NVD";
    public static final String SOURCE_GHSA = "GHSA";

    // CVE API Related
    public static final String NVD_API_BASE_URL = "https://services.nvd.nist.gov/rest/json/cves/2.0";
    public static final int CONNECTION_TIMEOUT_SECONDS = 60;
    public static final int MAX_CONNECTIONS = 50;
    public static final int MAX_IN_MEMORY_SIZE = 16 * 1024 * 1024; // 16 MB

    // Error Messages
    public static final String USER_NOT_FOUND = "User not found";
    public static final String VULNERABILITY_NOT_FOUND = "Vulnerability not found with ID: ";
    public static final String ERROR_FETCHING_CVES = "Error fetching CVEs: ";
    public static final String INVALID_CVE_KEYWORD = "CVE keyword cannot be empty";
    public static final String INVALID_POM_FILE = "Invalid POM file format";

    // API Endpoints
    public static final String API_USERS = "/api/users";
    public static final String API_VULNERABILITIES = "/api/vulnerabilities";
    public static final String API_CVES = "/api/cves";
    public static final String API_SCAN = "/scan";
    public static final String API_SEARCH = "/search";

    // Pagination
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    // Regarding Mails
    public static final String EMAIL_DELIVERY_FAILED = "Mail sending failed";
    public static final String TEMP_PASSWORD_GENERATION_FAILED = "TEMP_PASSWORD_GENERATION_FAILED";
    public static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#$%";
    public static final String PASSWORD_RESET_FAILED = "Password reset failed";
    public static final String PASSWORD_RESET_SUCCESS = "Password reset successful";
    public static final String PASSWORD_SETUP_REQUIRED = "Password setup is required. Please set up your password to continue.";
    public static final String PASSWORD_SETUP_SUCCESS = "Password setup successful";
}

