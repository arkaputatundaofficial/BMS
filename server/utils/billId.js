const Hashids = require("hashids/cjs");

const SALT = process.env.INVOICE_HASH_SALT || "saloon-bms-invoice-salt-v1";
const MIN_LENGTH = 6;
const ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

const hashids = new Hashids(SALT, MIN_LENGTH, ALPHABET);

/**
 * Mathematically encodes a numeric bill ID into a URL-friendly alphanumeric string.
 * Example: 1 -> "yVX1jw", 42 -> "dVW9bK"
 * @param {number|string} id 
 * @returns {string|null}
 */
function encodeBillId(id) {
    if (id === null || id === undefined) return null;
    const num = typeof id === "number" ? id : parseInt(id, 10);
    if (isNaN(num) || num < 0) return null;
    return hashids.encode(num);
}

/**
 * Mathematically decodes an alphanumeric string back to the underlying numeric bill ID.
 * Returns null if the code is invalid, tampered, or cannot be decoded.
 * Example: "yVX1jw" -> 1
 * @param {string} code 
 * @returns {number|null}
 */
function decodeBillId(code) {
    if (!code || typeof code !== "string") return null;
    const clean = code.trim().replace(/^#/, "");
    try {
        const decoded = hashids.decode(clean);
        if (decoded && decoded.length > 0) {
            return Number(decoded[0]);
        }
    } catch (e) {
        return null;
    }
    return null;
}

module.exports = {
    encodeBillId,
    decodeBillId
};
