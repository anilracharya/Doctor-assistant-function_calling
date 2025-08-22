package com.doctorassistant.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;

public class PatientDAO {
    private final Connection conn;

    public PatientDAO(Connection conn) {
        this.conn = conn;
    }

    public boolean addPatient(String name, String phone) {
        String sql = "INSERT INTO patients (name, phone) VALUES (?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, name);
            pstmt.setString(2, phone);
            return pstmt.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}
