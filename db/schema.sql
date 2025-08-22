CREATE TABLE IF NOT EXISTS doctor (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    specialty VARCHAR(50) NOT NULL,
    department VARCHAR(50),
    active BOOLEAN DEFAULT 1
);

CREATE TABLE IF NOT EXISTS patient (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(15),
    details VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS appointment (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    doctor_id INTEGER NOT NULL,
    patient_id INTEGER NOT NULL,
    appointment_date DATE NOT NULL,
    appointment_time TIME NOT NULL,
    status VARCHAR(20) DEFAULT 'BOOKED',
    FOREIGN KEY (doctor_id) REFERENCES doctor(id),
    FOREIGN KEY (patient_id) REFERENCES patient(id)
);

CREATE TABLE IF NOT EXISTS doctor_availability (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    doctor_id INTEGER NOT NULL,
    available_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    is_booked BOOLEAN DEFAULT 0,
    appointment_id INTEGER,
    FOREIGN KEY (doctor_id) REFERENCES doctor(id),
    FOREIGN KEY (appointment_id) REFERENCES appointment(id)
);

-- Sample Data
INSERT INTO doctor (name, specialty, department, active) VALUES
('Dr. Smith', 'Orthopedic', 'Orthopedics', 1),
('Dr. Jones', 'Dermatologist', 'Dermatology', 1);

INSERT INTO patient (name, phone, details) VALUES
('John Doe', '1234567890', 'No known allergies');
