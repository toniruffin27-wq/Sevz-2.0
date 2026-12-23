package com.example.jarvis;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;

/** Small HTTP client for the OpenJarvis server. No third-party libraries. */
public final class Api {

    public static final int CONNECT_TIMEOUT = 15000;
    public static final int READ_TIMEOUT = 300000;
    public static final int CHAT_TIMEOUT = 600000;
    public static final int PULL_TIMEOUT = 900000;

    private Api() {}

    public static class ApiException extends Exception {
        public final int code;

        public ApiException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    private static final String NO_KEY = "No API key. Open Settings and enter the key.";

    public static String base(Context c) {
        String url = Prefs.getUrl(c);
        if (url == null) return "";
        url = url.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return url;
    }

    public static String url(Context c, String path) {
        if (!path.startsWith("/")) path = "/" + path;
        return base(c) + path;
    }

    public static HttpURLConnection open(Context c, String method, String path, int readTimeout)
            throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url(c, path)).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(CONNECT_TIMEOUT);
        conn.setReadTimeout(readTimeout);
        conn.setUseCaches(false);
        conn.setInstanceFollowRedirects(true);
        String key = Prefs.getKey(c);
        if (key != null && !key.isEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer " + key);
        }
        conn.setRequestProperty("Accept", "application/json, text/event-stream, */*");
        return conn;
    }

    public static String call(Context c, String method, String path, String jsonBody) throws ApiException {
        return call(c, method, path, jsonBody, READ_TIMEOUT);
    }

    public static String call(Context c, String method, String path, String jsonBody, int readTimeout)
            throws ApiException {
        if (base(c).isEmpty()) {
            throw new ApiException(0, "No server address. Open Settings and enter the server URL.");
        }
        if (Prefs.getKey(c).isEmpty()) {
            throw new ApiException(401, NO_KEY);
        }
        HttpURLConnection conn = null;
        try {
            conn = open(c, method, path, readTimeout);
            if (jsonBody != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] data = jsonBody.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(data);
                }
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String body = readAll(is);
            if (code >= 400) throw new ApiException(code, friendly(code, body));
            return body;
        } catch (ApiException e) {
            throw e;
        } catch (SocketTimeoutException e) {
            throw new ApiException(0, "The server took too long to answer. The model may still be loading. Try again.");
        } catch (ConnectException e) {
            throw new ApiException(0, "Server not running or not reachable at " + base(c) + ". Start OpenJarvis on the tablet.");
        } catch (UnknownHostException e) {
            throw new ApiException(0, "Server address not found: " + base(c) + ". Check Settings.");
        } catch (IOException e) {
            throw new ApiException(0, "Network error with " + base(c) + ": " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static byte[] download(Context c, String path, int readTimeout) throws ApiException {
        if (base(c).isEmpty()) {
            throw new ApiException(0, "No server address. Open Settings and enter the server URL.");
        }
        if (Prefs.getKey(c).isEmpty()) {
            throw new ApiException(401, NO_KEY);
        }
        HttpURLConnection conn = null;
        try {
            conn = open(c, "GET", path, readTimeout);
            int code = conn.getResponseCode();
            if (code >= 400) {
                String body = readAll(conn.getErrorStream());
                throw new ApiException(code, friendly(code, body));
            }
            try (InputStream is = conn.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) != -1) out.write(buf, 0, n);
                return out.toByteArray();
            }
        } catch (ApiException e) {
            throw e;
        } catch (SocketTimeoutException e) {
            throw new ApiException(0, "The server took too long to answer.");
        } catch (IOException e) {
            throw new ApiException(0, "Network error with " + base(c) + ": " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static byte[] postForBytes(Context c, String path, String jsonBody, int readTimeout) throws ApiException {
        if (base(c).isEmpty()) {
            throw new ApiException(0, "No server address. Open Settings and enter the server URL.");
        }
        if (Prefs.getKey(c).isEmpty()) {
            throw new ApiException(401, NO_KEY);
        }
        HttpURLConnection conn = null;
        try {
            conn = open(c, "POST", path, readTimeout);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] data = jsonBody.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(data);
            }
            int code = conn.getResponseCode();
            if (code >= 400) {
                String body = readAll(conn.getErrorStream());
                throw new ApiException(code, friendly(code, body));
            }
            try (InputStream is = conn.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) != -1) out.write(buf, 0, n);
                return out.toByteArray();
            }
        } catch (ApiException e) {
            throw e;
        } catch (SocketTimeoutException e) {
            throw new ApiException(0, "The server took too long to answer.");
        } catch (IOException e) {
            throw new ApiException(0, "Network error with " + base(c) + ": " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static String upload(Context c, String path, String field, String filename, byte[] data,
                                String title, int readTimeout) throws ApiException {
        if (base(c).isEmpty()) {
            throw new ApiException(0, "No server address. Open Settings and enter the server URL.");
        }
        if (Prefs.getKey(c).isEmpty()) {
            throw new ApiException(401, NO_KEY);
        }
        HttpURLConnection conn = null;
        try {
            String boundary = "----Sevz" + System.currentTimeMillis();
            conn = open(c, "POST", path, readTimeout);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (title != null && !title.isEmpty()) {
                out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                out.write("Content-Disposition: form-data; name=\"title\"\r\n\r\n".getBytes(StandardCharsets.UTF_8));
                out.write(title.getBytes(StandardCharsets.UTF_8));
                out.write("\r\n".getBytes(StandardCharsets.UTF_8));
            }
            out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(("Content-Disposition: form-data; name=\"" + field + "\"; filename=\"" + filename + "\"\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            out.write("Content-Type: application/octet-stream\r\n\r\n".getBytes(StandardCharsets.UTF_8));
            out.write(data);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            try (OutputStream os = conn.getOutputStream()) {
                os.write(out.toByteArray());
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String body = readAll(is);
            if (code >= 400) throw new ApiException(code, friendly(code, body));
            return body;
        } catch (ApiException e) {
            throw e;
        } catch (SocketTimeoutException e) {
            throw new ApiException(0, "The upload took too long. Try a smaller file.");
        } catch (IOException e) {
            throw new ApiException(0, "Upload failed: " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static String readAll(InputStream is) throws IOException {
        if (is == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        try (InputStream in = is) {
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        }
        return out.toString("UTF-8");
    }

    public static String detailOf(String body) {
        if (body == null) return "";
        try {
            JSONObject o = new JSONObject(body);
            Object d = o.opt("detail");
            if (d instanceof JSONObject || d instanceof JSONArray) return d.toString();
            if (d instanceof String) return (String) d;
        } catch (Exception ignored) {
        }
        String t = body.trim();
        if (t.length() > 300) t = t.substring(0, 300) + "...";
        return t;
    }

    public static String friendly(int code, String body) {
        String d = detailOf(body);
        String tail = d.isEmpty() ? "" : " " + d;
        if (code == 401) {
            if (d.toLowerCase().contains("missing authorization")) {
                return "No API key was sent. Open Settings and enter the key.";
            }
            return "Wrong API key. Open Settings and check the key." + (d.isEmpty() ? "" : " (" + d + ")");
        }
        if (code == 403) return "The server refused this action (403)." + tail;
        if (code == 404) return d.isEmpty() ? "Not found on the server." : d;
        if (code == 422) return "The server did not accept the request (422)." + tail;
        if (code == 503) return "The server is not ready (503)." + tail;
        if (code >= 500) return "Server error " + code + "." + tail;
        return "Server answered " + code + "." + tail;
    }
}
