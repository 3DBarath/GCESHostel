CREATE TABLE IF NOT EXISTS mess_wastage (
    date DATE PRIMARY KEY,
    bf_type TEXT NOT NULL DEFAULT 'NONE' CHECK (bf_type IN ('NONE', 'WASTAGE', 'SHORTAGE')),
    bf_qty INTEGER NOT NULL DEFAULT 0 CHECK (bf_qty >= 0),
    ln_type TEXT NOT NULL DEFAULT 'NONE' CHECK (ln_type IN ('NONE', 'WASTAGE', 'SHORTAGE')),
    ln_qty INTEGER NOT NULL DEFAULT 0 CHECK (ln_qty >= 0),
    dn_type TEXT NOT NULL DEFAULT 'NONE' CHECK (dn_type IN ('NONE', 'WASTAGE', 'SHORTAGE')),
    dn_qty INTEGER NOT NULL DEFAULT 0 CHECK (dn_qty >= 0),
    updated_by TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
