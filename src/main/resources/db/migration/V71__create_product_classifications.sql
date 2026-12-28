CREATE TABLE product_categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(30) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE product_types (
    id BIGSERIAL PRIMARY KEY,
    category_id BIGINT NOT NULL REFERENCES product_categories(id) ON DELETE CASCADE,
    name VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_product_types_category_name UNIQUE (category_id, name)
);

CREATE INDEX idx_product_types_category_id ON product_types(category_id);

INSERT INTO product_categories (name) VALUES ('FOOTWEAR'), ('APPAREL'), ('ACCESSORIES');

INSERT INTO product_types (category_id, name)
SELECT c.id, t.name
FROM product_categories c
CROSS JOIN (VALUES
    ('FOOTWEAR', 'LIFESTYLE_SNEAKERS'),
    ('FOOTWEAR', 'CASUAL_SNEAKERS'),
    ('FOOTWEAR', 'RUNNING_SHOES'),
    ('FOOTWEAR', 'TENNIS_SHOES'),
    ('FOOTWEAR', 'PICKLEBALL_SHOES'),
    ('FOOTWEAR', 'BASKETBALL_SHOES'),
    ('FOOTWEAR', 'TRAINING_SHOES'),
    ('FOOTWEAR', 'FOOTBALL_BOOTS'),
    ('FOOTWEAR', 'SANDALS'),
    ('FOOTWEAR', 'CLOGS'),
    ('APPAREL', 'T_SHIRT'),
    ('APPAREL', 'JACKET'),
    ('APPAREL', 'HOODIE'),
    ('APPAREL', 'PANTS'),
    ('APPAREL', 'SHORTS'),
    ('APPAREL', 'JERSEY'),
    ('ACCESSORIES', 'CAP'),
    ('ACCESSORIES', 'SOCKS'),
    ('ACCESSORIES', 'BAG')
) AS t(category_name, name)
WHERE c.name = t.category_name;
