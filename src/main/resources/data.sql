-- Başlangıç örnek verileri (Eğer tablolar boşsa)
INSERT IGNORE INTO authors (id, name, address) VALUES
(1, 'Ahmet Yilmaz', 'Istanbul, Turkiye'),
(2, 'Elif Kaya', 'Ankara, Turkiye'),
(3, 'Mehmet Demir', 'Izmir, Turkiye');

INSERT IGNORE INTO patents (id, title, description) VALUES
(101, 'AI Traffic Sensor', 'Real-time smart intersection controller'),
(102, 'Quantum Key Box', 'Post-quantum hardware encryption unit'),
(103, 'Bio-Polymer Film', 'Biodegradable packaging film coating');

INSERT IGNORE INTO certifications (id, author_id, patent_id, issue_date, duration, image_name) VALUES
(1, 1, 101, '2024-03-15', 10, 'patent_101.png'),
(2, 2, 102, '2025-01-20', 15, 'patent_102.png'),
(3, 3, 103, '2025-06-10', 20, 'patent_103.png');
