package com.doctorassistant.dao;

import java.sql.*;

public class AppointmentDAO {
    private final Connection conn;

    public AppointmentDAO(Connection conn) {
        this.conn = conn;
    }

    public boolean isSlotAvailable(String doctorName, String date, String time) {
        String sql = "SELECT COUNT(1) FROM appointments WHERE doctor_name = ? AND date = ? AND time = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, doctorName);
            ps.setString(2, date);
            ps.setString(3, time);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            // if unknown, be safe and say not available
            return false;
        }
    }

    /** returns true on success, false on conflict or error */
    public boolean bookAppointment(String doctorName, String patientName, String date, String time) {
        String sql = "INSERT INTO appointments(doctor_name, patient_name, date, time) VALUES(?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, doctorName);
            ps.setString(2, patientName);
            ps.setString(3, date);
            ps.setString(4, time);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            // UNIQUE constraint violation -> conflict
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("unique")) {
                return false;
            }
            // SQLITE_BUSY protection: treat as failure
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("database is locked")) {
                return false;
            }
            e.printStackTrace();
            return false;
        }
    }
}
