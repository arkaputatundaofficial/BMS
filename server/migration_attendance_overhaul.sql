-- 1. Add schedule columns to profiles table
ALTER TABLE profiles 
ADD COLUMN IF NOT EXISTS current_schedule JSONB DEFAULT NULL,
ADD COLUMN IF NOT EXISTS new_schedule JSONB DEFAULT NULL;

-- 2. Create fingerprints table with 16-digit primary key
CREATE TABLE IF NOT EXISTS fingerprints (
    id VARCHAR(16) PRIMARY KEY,
    profile_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL DEFAULT 'Fingerprint 1',
    template_data TEXT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

-- Index for fast lookup by profile
CREATE INDEX IF NOT EXISTS idx_fingerprints_profile_id ON fingerprints(profile_id);
