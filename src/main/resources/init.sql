-- Drop tables if they already exist (safe for repeated runs)
DROP TABLE IF EXISTS appointments;
DROP TABLE IF EXISTS doctors;

-- Create doctors table
CREATE TABLE doctors (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    specialty TEXT NOT NULL
);

-- Insert sample doctors
INSERT INTO doctors (name, specialty) VALUES
    ('Dr. Arjun Mehta', 'Dermatologist'),
    ('Dr. Priya Sharma', 'Orthopedic Surgeon'),
    ('Dr. Ravi Patel', 'Cardiologist'),
    ('Dr. Neha Sinha', 'Pediatrics'),
    ('Dr. Amit Gupta', 'General Medicine'),
    ('Dr. Sunita Rao', 'ENT'),
    ('Dr. Kunal Saxena', 'Dermatologist'),
    ('Dr. Sneha Chawla', 'Orthopedic Surgeon');

-- Create appointments table
CREATE TABLE appointments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    doctor_name TEXT NOT NULL,
    patient_name TEXT NOT NULL,
    date TEXT NOT NULL,
    time TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_appointment
ON appointments(doctor_name, date, time);
