const crypto = require('crypto');

/**
 * Generates a 16-digit numeric string.
 * The first digit is guaranteed to be between 1-9 to avoid leading zero issues.
 */
function generate16DigitId() {
    const firstDigit = Math.floor(1 + Math.random() * 9);
    let remaining = '';
    const bytes = crypto.randomBytes(16);
    for (let i = 0; i < 15; i++) {
        remaining += String(bytes[i] % 10);
    }
    return String(firstDigit) + remaining;
}

/**
 * Generates a unique 16-digit ID by checking against the fingerprints table.
 */
async function generateUniqueFingerprintId(supabase) {
    let id;
    let isUnique = false;
    let attempts = 0;

    while (!isUnique && attempts < 10) {
        attempts++;
        id = generate16DigitId();
        const { data, error } = await supabase
            .from('fingerprints')
            .select('id')
            .eq('id', id)
            .maybeSingle();

        if (!error && !data) {
            isUnique = true;
        }
    }

    if (!isUnique) {
        // Fallback: timestamp-based 16 digits
        const ts = String(Date.now()); // 13 digits
        const rand = String(Math.floor(100 + Math.random() * 900)); // 3 digits
        id = ts + rand;
    }

    return id;
}

module.exports = {
    generate16DigitId,
    generateUniqueFingerprintId
};
