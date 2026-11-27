-- ============================================================
--  ReservationDB : script de création (schéma + données de test)
--  Compatible MySQL 8 / MariaDB 10 (XAMPP, WAMP, MySQL Workbench)
-- ============================================================

CREATE DATABASE IF NOT EXISTS ReservationDB
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE ReservationDB;

DROP TABLE IF EXISTS Reservation;
DROP TABLE IF EXISTS Salle;
DROP TABLE IF EXISTS Utilisateur;

-- ---------- Utilisateur ----------
-- motDePasse contient le hash SHA-256 (hexadécimal) du mot de passe
CREATE TABLE Utilisateur (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    nom         VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL UNIQUE,
    motDePasse  VARCHAR(64)  NOT NULL,
    role        ENUM('ADMIN','USER') NOT NULL DEFAULT 'USER'
) ENGINE=InnoDB;

-- ---------- Salle ----------
CREATE TABLE Salle (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    nom         VARCHAR(100) NOT NULL UNIQUE,
    type        VARCHAR(50)  NOT NULL,
    capacite    INT          NOT NULL,
    disponible  TINYINT(1)   NOT NULL DEFAULT 1,
    CONSTRAINT chk_capacite CHECK (capacite > 0)
) ENGINE=InnoDB;

-- ---------- Reservation ----------
CREATE TABLE Reservation (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    idUtilisateur  INT  NOT NULL,
    idSalle        INT  NOT NULL,
    date           DATE NOT NULL,
    heureDebut     TIME NOT NULL,
    heureFin       TIME NOT NULL,
    motif          VARCHAR(255),
    statut         ENUM('CONFIRMEE','ANNULEE') NOT NULL DEFAULT 'CONFIRMEE',
    CONSTRAINT fk_res_utilisateur FOREIGN KEY (idUtilisateur)
        REFERENCES Utilisateur(id) ON DELETE CASCADE,
    CONSTRAINT fk_res_salle FOREIGN KEY (idSalle)
        REFERENCES Salle(id) ON DELETE RESTRICT,
    CONSTRAINT chk_heures CHECK (heureDebut < heureFin),
    INDEX idx_res_salle_date (idSalle, date)
) ENGINE=InnoDB;

-- ---------- Données de test ----------
-- Comptes : admin@ecole.ma / admin123  (ADMIN)
--           ahmed@ecole.ma, salma@ecole.ma, youssef@ecole.ma / user123 (USER)
INSERT INTO Utilisateur (nom, email, motDePasse, role) VALUES
 ('Administrateur',     'admin@ecole.ma',   SHA2('admin123', 256), 'ADMIN'),
 ('Ahmed Benali',       'ahmed@ecole.ma',   SHA2('user123', 256),  'USER'),
 ('Salma El Idrissi',   'salma@ecole.ma',   SHA2('user123', 256),  'USER'),
 ('Youssef Amrani',     'youssef@ecole.ma', SHA2('user123', 256),  'USER');

INSERT INTO Salle (nom, type, capacite, disponible) VALUES
 ('Salle A101',          'Cours',         40,  1),
 ('Amphi 1',             'Amphithéâtre',  200, 1),
 ('Labo Info 1',         'Laboratoire',   30,  1),
 ('Salle de réunion R1', 'Réunion',       12,  1),
 ('Salle B202',          'Cours',         35,  0);

INSERT INTO Reservation (idUtilisateur, idSalle, date, heureDebut, heureFin, motif, statut) VALUES
 (2, 1, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '08:00:00', '10:00:00', 'Cours de Java avancée',   'CONFIRMEE'),
 (3, 3, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '10:00:00', '12:00:00', 'TP Bases de données',     'CONFIRMEE'),
 (4, 4, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '14:00:00', '15:30:00', 'Réunion de projet',       'CONFIRMEE'),
 (2, 2, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '09:00:00', '11:00:00', 'Conférence invitée',      'CONFIRMEE'),
 (3, 1, DATE_ADD(CURDATE(), INTERVAL 4 DAY), '16:00:00', '18:00:00', 'Soutien (annulée)',       'ANNULEE');
