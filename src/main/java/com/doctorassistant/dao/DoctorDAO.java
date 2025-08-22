package com.doctorassistant.dao;

import java.sql.*;
import java.util.*;

import com.doctorassistant.Doctor;

public class DoctorDAO {
    private final Connection conn;

    public DoctorDAO(Connection conn) {
        this.conn = conn;
    }

    public List<Doctor> getAllDoctors() {
        List<Doctor> doctors = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM doctors")) {
            while (rs.next()) {
                doctors.add(new Doctor(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("specialty")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return doctors;
    }

 // DoctorDAO.java

public Doctor findFirstBySpecialty(String specialty) {
    String sql = "SELECT * FROM doctors WHERE lower(specialty)=? LIMIT 1";
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, specialty.trim().toLowerCase());
        try (ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return new Doctor(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("specialty")
                );
            }
        }
    } catch (SQLException e) {
        e.printStackTrace();
    }
    return null;
}

public List<Doctor> findBySpecialtyContains(String specialty) {
    List<Doctor> doctors = new ArrayList<>();
    String s = specialty.trim().toLowerCase();

    // try exact, contains and prefix (dermatolog%)
    String sql =
        "SELECT * FROM doctors " +
        "WHERE lower(specialty) = ? " +
        "   OR lower(specialty) LIKE ? " +
        "   OR lower(specialty) LIKE ?";

    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, s);
        ps.setString(2, "%" + s + "%");
        // prefix on the “root” (helps dermatologist/dermatology)
        String root = s.replaceAll("(ologist|ology|surgeon)$", "");
        if (root.length() < 5) root = s; // fallback if very short
        ps.setString(3, root + "%");

        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                doctors.add(new Doctor(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("specialty")
                ));
            }
        }
    } catch (SQLException e) {
        e.printStackTrace();
    }
    return doctors;
}

}
