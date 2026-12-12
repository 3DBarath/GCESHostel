CREATE TABLE IF NOT EXISTS mess_billing_cycles (
    id BIGSERIAL PRIMARY KEY,
    month VARCHAR(7) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    groceries_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    vegetables_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    milk_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    gas_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    provisions_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    water_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    misc_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    guest_income_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    egg_total_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    chicken_total_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    workers_salary_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    net_expense NUMERIC(12, 2) NOT NULL DEFAULT 0,
    total_mess_days INTEGER NOT NULL DEFAULT 0,
    exact_daily_rate NUMERIC(12, 4) NOT NULL DEFAULT 0,
    rounded_daily_rate NUMERIC(12, 2) NOT NULL DEFAULT 0,
    egg_rate NUMERIC(12, 2) NOT NULL DEFAULT 0,
    chicken_rate NUMERIC(12, 2) NOT NULL DEFAULT 0,
    salary_per_student NUMERIC(12, 2) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    generated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS mess_bill_items (
    id BIGSERIAL PRIMARY KEY,
    cycle_id BIGINT NOT NULL REFERENCES mess_billing_cycles(id) ON DELETE CASCADE,
    student_id VARCHAR(255) NOT NULL REFERENCES students(user_id) ON DELETE CASCADE,
    roll_number BIGINT,
    student_name VARCHAR(255) NOT NULL,
    gender VARCHAR(20) NOT NULL,
    dept VARCHAR(50) NOT NULL,
    year INTEGER NOT NULL,
    total_days INTEGER NOT NULL,
    reduction_days INTEGER NOT NULL DEFAULT 0,
    mess_days INTEGER NOT NULL,
    daily_rate NUMERIC(12, 2) NOT NULL,
    mess_charge NUMERIC(12, 2) NOT NULL,
    egg_count INTEGER NOT NULL DEFAULT 0,
    egg_charge NUMERIC(12, 2) NOT NULL DEFAULT 0,
    chicken_count INTEGER NOT NULL DEFAULT 0,
    chicken_charge NUMERIC(12, 2) NOT NULL DEFAULT 0,
    salary_charge NUMERIC(12, 2) NOT NULL DEFAULT 0,
    previous_dues_amt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    total_amount NUMERIC(12, 2) NOT NULL,
    payment_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    receipt_no VARCHAR(100),
    payment_date DATE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_mess_bill_items_cycle_student UNIQUE (cycle_id, student_id)
);

CREATE INDEX IF NOT EXISTS idx_mess_bill_items_cycle_id ON mess_bill_items(cycle_id);
CREATE INDEX IF NOT EXISTS idx_mess_bill_items_student_id ON mess_bill_items(student_id);
CREATE INDEX IF NOT EXISTS idx_mess_bill_items_payment_status ON mess_bill_items(payment_status);
