CREATE TABLE IF NOT EXISTS check_ins (
    recorded_on DATE PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS plans (
    starts_on DATE PRIMARY KEY,
    goal VARCHAR(12) NOT NULL,
    target INTEGER NOT NULL CHECK (target > 0),
    height_cm DECIMAL(5,1),
    weight_kg DECIMAL(5,1)
);

CREATE TABLE IF NOT EXISTS meals (
    id UUID PRIMARY KEY,
    recorded_on DATE NOT NULL,
    category VARCHAR(12) NOT NULL,
    name VARCHAR(80) NOT NULL,
    kcal INTEGER NOT NULL CHECK (kcal > 0),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS meals_date ON meals(recorded_on, created_at);
