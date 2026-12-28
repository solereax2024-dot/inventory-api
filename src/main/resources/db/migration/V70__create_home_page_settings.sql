CREATE TABLE home_page_settings (
    id SMALLINT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    hero_title VARCHAR(180) NOT NULL DEFAULT '',
    hero_subtitle VARCHAR(500) NOT NULL DEFAULT '',
    hero_image_url VARCHAR(500) NOT NULL DEFAULT '',
    hero_button_label VARCHAR(80) NOT NULL DEFAULT '',
    hero_button_url VARCHAR(300) NOT NULL DEFAULT '/collections',
    hero_visible BOOLEAN NOT NULL DEFAULT FALSE,
    new_arrivals_title VARCHAR(120) NOT NULL DEFAULT 'New Arrivals',
    new_arrival_product_ids TEXT NOT NULL DEFAULT '',
    new_arrivals_visible BOOLEAN NOT NULL DEFAULT TRUE,
    featured_title VARCHAR(120) NOT NULL DEFAULT 'Featured Picks',
    featured_product_ids TEXT NOT NULL DEFAULT '',
    featured_visible BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
