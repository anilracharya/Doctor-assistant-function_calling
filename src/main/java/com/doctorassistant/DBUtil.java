package com.doctorassistant;

import java.sql.Connection;
import java.sql.DriverManager;

public class DBUtil {
    public static Connection getConnection() throws Exception {
        String url = "jdbc:sqlite:C:/Users/Lenovo/clinic.db"; // Use your DB file path
        return DriverManager.getConnection(url);
    }
}
