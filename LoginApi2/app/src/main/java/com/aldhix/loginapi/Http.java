package com.aldhix.loginapi;


import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class Http {
   Context context;
   private String url, method = "GET", data=null, response=null;
   private Integer statusCode = 0;
   private Boolean token = false;
   private LocalStorage localStorage;

    public Http(Context context, String url) {
        this.context = context;
        this.url = url;
        localStorage = new LocalStorage(context);
    }



    public void setMethod(String method) {
        this.method = method.toUpperCase();
    }

    public void setData(String data) {
        this.data = data;
    }

    public void setToken(Boolean token) {
        this.token = token;
    }

    public String getResponse() {
        return response;
    }

    public Integer getStatusCode() {
        return statusCode;
    }
    public void send(){
        HttpURLConnection connection = null;
        statusCode = 0;
        response = null;
        try{
            URL sUrl = new URL(url);
            connection = (HttpURLConnection) sUrl.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestMethod(method);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("X-Requested-With", "XMLHttpRequest");
            if(token){
                connection.setRequestProperty("Authorization", "Bearer " +localStorage.getToken());
            }
            if(! method.equals("GET")){
                connection.setDoOutput(true);
            }
            if(data != null){
                try (OutputStream os = connection.getOutputStream()) {
                    os.write(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            }
            statusCode = connection.getResponseCode();

            InputStream stream = statusCode >= 200 && statusCode <= 299
                ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) return;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8))) {
                StringBuilder body = new StringBuilder();
                char[] buffer = new char[4096];
                for (int count; (count = reader.read(buffer)) != -1;) {
                    if (body.length() + count > 1024 * 1024) {
                        statusCode = 0;
                        return;
                    }
                    body.append(buffer, 0, count);
                }
                response = body.toString();
            }
        } catch (IOException | IllegalArgumentException ignored) {
            statusCode = 0;
            response = null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public String getEmail() {
        return localStorage.getEmail();
    }
}