CREATE TABLE products (
    sku VARCHAR(80) PRIMARY KEY,
    model VARCHAR(120) NOT NULL,
    family VARCHAR(120) NOT NULL,
    name VARCHAR(180) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    image_url VARCHAR(1000) NOT NULL,
    product_url VARCHAR(1000) NOT NULL
);
CREATE TABLE inventory (
    sku VARCHAR(80) PRIMARY KEY REFERENCES products(sku),
    available INTEGER NOT NULL CHECK (available >= 0),
    version BIGINT NOT NULL DEFAULT 0
);

INSERT INTO products (sku, model, family, name, description, image_url, product_url) VALUES
('ETX-2i-100G', 'ETX-2i-100G', 'Carrier Edge', 'ETX-2i-100G', 'Carrier Ethernet access and demarcation for high-speed business services and data-center connectivity.', '/images/etx-2i-100g.png', 'https://www.rad.com/product/ethernet-access-devices-routers/etx-2i-100g-mef-carrier-ethernet-device/'),
('ETX-2i-400G', 'ETX-2i-400G', 'Carrier Edge', 'ETX-2i-400G', '400G Carrier Ethernet demarcation and aggregation for data centers, cloud, enterprise, and edge networks.', '/images/etx-2i-400g.png', 'https://www.rad.com/product/ethernet-access-devices-routers/etx-2i-400g-ethernet-demarcation-and-aggregation-device/'),
('PowerFlow-2-10G', 'PowerFlow-2-10G', 'Critical Networks', 'PowerFlow-2-10G', 'Industrial Ethernet switch for ruggedized operational networks, including power utilities, railways, and traffic systems.', '/images/powerflow-2-10g.png', 'https://www.rad.com/product/multiservice-devices-routers/powerflow-2-10g-industrial-core-switch/');
INSERT INTO inventory (sku, available) VALUES
('ETX-2i-100G', 14),
('ETX-2i-400G', 5),
('PowerFlow-2-10G', 23);
