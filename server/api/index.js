const dns = require("node:dns");
if (dns.setDefaultResultOrder) {
    dns.setDefaultResultOrder("ipv4first");
}
require("dotenv").config();

const express = require("express");
const cors = require("cors");
const path = require("path");
const fs = require("fs");

const PORT = process.env.PORT || 8080;

const productsRouter = require("../routes/products");
const servicesRouter = require("../routes/services");
const authRouter = require("../routes/auth");
const billingRouter = require("../routes/billing");
const { router: attendanceRouter, runDailyRolloverInternal } = require("../routes/attendance");
const supabase = require("../supabaseClient");
const { encodeBillId, decodeBillId } = require("../utils/billId");

const app = express();

app.use(cors());
app.use(express.json({ limit: "10mb" }));
app.use(express.urlencoded({ extended: true, limit: "10mb" }));

app.use("/views/invoiceWeb", express.static(path.join(__dirname, "../views/invoiceWeb")));

// Routes
app.use("/api/auth", authRouter);
app.use("/api/catalogue/products", productsRouter);
app.use("/api/catalogue/services", servicesRouter);
app.use("/api/billing", billingRouter);
app.use("/api/attendance", attendanceRouter);

// Health check
app.get("/", (req, res) => {
  res.json({
    success: true,
    message: "Server is working"
  });
});

// Helper to fetch invoice using mathematically decoded bill ID or direct bill_id
async function fetchInvoiceByBillId(billId) {
    if (!billId || typeof billId !== "string") return null;
    const cleanId = billId.trim();

    // 1. Mathematically decode alphanumeric bill ID (e.g. ujKY3a -> numeric ID)
    const decodedNumericId = decodeBillId(cleanId);
    if (decodedNumericId) {
        const { data, error } = await supabase
            .from("invoices")
            .select(`
                *,
                customers ( phone, name )
            `)
            .eq("id", decodedNumericId)
            .single();
        if (!error && data) {
            return { invoice: data, billId: cleanId };
        }
    }

    // 2. Query by bill_id column directly
    const { data: byBillId, error: errBillId } = await supabase
        .from("invoices")
        .select(`
            *,
            customers ( phone, name )
        `)
        .eq("bill_id", cleanId)
        .single();
    if (!errBillId && byBillId) {
        return { invoice: byBillId, billId: cleanId };
    }

    // 3. Fallback: query by raw numeric ID if numeric
    if (/^\d+$/.test(cleanId)) {
        const { data: byNum, error: errNum } = await supabase
            .from("invoices")
            .select(`
                *,
                customers ( phone, name )
            `)
            .eq("id", parseInt(cleanId, 10))
            .single();
        if (!errNum && byNum) {
            const computedId = encodeBillId(byNum.id) || cleanId;
            return { invoice: byNum, billId: computedId };
        }
    }

    return null;
}

// Public Invoice PDF Download (Redirect directly to invoice viewer with auto-download trigger)
app.all("/:billId/download", (req, res) => {
    const { billId } = req.params;
    res.redirect(`/${billId}?download=1`);
});

// Public Invoice Viewer (Alphanumeric Bill ID e.g. /ujKY3a)
app.all("/:billId", async (req, res, next) => {
    try {
        const { billId } = req.params;
        if (["api", "views", "favicon.ico"].includes(billId.toLowerCase())) {
            return next();
        }

        const result = await fetchInvoiceByBillId(billId);

        if (!result) {
            return res.status(404).send(`
                <div style="font-family:sans-serif; text-align:center; padding-top:100px; color:#444;">
                    <h2>Invoice Not Found</h2>
                    <p>This invoice does not exist or the link has expired.</p>
                </div>
            `);
        }

        const { invoice, billId: canonicalBillId } = result;
        const shouldDownload = Boolean(
            (req.body && (req.body.download === true || req.body.download === "true" || req.body.download === 1 || req.body.download === "1")) ||
            (req.query && (req.query.download === "1" || req.query.download === "true"))
        );

        invoice.bill_id = canonicalBillId;
        invoice.prompt_download = shouldDownload;

        const itemsHtml = (invoice.items || []).map(item => `
            <tr>
                <td>${item.item_name}</td>
                <td>${item.qty}</td>
                <td>₹${item.unit_price.toFixed(2)}</td>
                <td>₹${item.line_total.toFixed(2)}</td>
            </tr>
        `).join('');

        const tplItemsHtml = (invoice.items || []).map((item, idx) => `
            <tr class="item-row">
                <td class="col-num text-center">${idx + 1}</td>
                <td class="col-desc text-left">${item.item_name}</td>
                <td class="col-qty text-center">${item.qty}</td>
                <td class="col-price text-right">₹${item.unit_price.toFixed(2)}</td>
                <td class="col-total text-right">₹${item.line_total.toFixed(2)}</td>
            </tr>
        `).join('');

        const templatePath = path.join(__dirname, "../views/invoiceWeb/index.html");
        let html = fs.readFileSync(templatePath, "utf8");

        const cssPath = path.join(__dirname, "../views/invoiceWeb/style.css");
        if (fs.existsSync(cssPath)) {
            const css = fs.readFileSync(cssPath, "utf8");
            html = html.replace('<link rel="stylesheet" href="/views/invoiceWeb/style.css">', `<style>${css}</style>`);
        }

        const jsPath = path.join(__dirname, "../views/invoiceWeb/script.js");
        if (fs.existsSync(jsPath)) {
            const js = fs.readFileSync(jsPath, "utf8");
            html = html.replace('<script src="/views/invoiceWeb/script.js"></script>', `<script>${js}</script>`);
        }

        html = html
            .replace(/{{INVOICE_ID}}/g, canonicalBillId)
            .replace(/{{DATE}}/g, new Date(invoice.created_at).toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' }))
            .replace(/{{PHONE}}/g, invoice.customer_phone || invoice.customers?.phone || "N/A")
            .replace(/{{NAME}}/g, invoice.customer_name || invoice.customers?.name || "Customer")
            .replace(/{{PAYMENT_MODE}}/g, invoice.payment_mode)
            .replace(/{{ITEMS_HTML}}/g, itemsHtml)
            .replace(/{{TPL_ITEMS_HTML}}/g, tplItemsHtml)
            .replace(/{{SUBTOTAL}}/g, invoice.subtotal.toFixed(2))
            .replace(/{{PERCENTAGE_DISCOUNT}}/g, (invoice.percentage_discount || 0).toFixed(2))
            .replace(/{{COIN_DISCOUNT}}/g, (invoice.coin_discount || 0).toFixed(2))
            .replace(/{{ADDITIONAL_DISCOUNT}}/g, (invoice.additional_discount || 0).toFixed(2))
            .replace(/{{COINS_LOG}}/g, invoice.coins_log || "—")
            .replace(/{{TOTAL}}/g, invoice.total.toFixed(2))
            .replace(/{{INVOICE_JSON}}/g, JSON.stringify(invoice));

        res.send(html);
    } catch (err) {
        console.error("Public Invoice Route Error:", err);
        res.status(500).send("<h1 style='text-align:center; margin-top:50px; font-family:sans-serif;'>Server Error</h1>");
    }
});

// Setup automatic midnight daily rollover (runs in local persistent Node server)
let lastRolloverDateString = new Date().toDateString();

setInterval(async () => {
    const todayDateString = new Date().toDateString();
    if (todayDateString !== lastRolloverDateString) {
        console.log(`[Scheduler] Date changed from ${lastRolloverDateString} to ${todayDateString}. Executing daily rollover...`);
        lastRolloverDateString = todayDateString;
        try {
            await runDailyRolloverInternal();
            console.log("[Scheduler] Daily rollover completed successfully.");
        } catch (err) {
            console.error("[Scheduler] Daily rollover failed:", err);
        }
    }
}, 60000); // Check once a minute

// Run startup catchup check to make sure yesterday's rollover wasn't missed
setTimeout(async () => {
    console.log("[Startup] Checking for missed daily attendance rollovers...");
    const maxRetries = 3;
    for (let attempt = 1; attempt <= maxRetries; attempt++) {
        try {
            const result = await runDailyRolloverInternal();
            if (result && result.skipped) {
                console.log("[Startup] Missed rollover check: No action required.");
            } else if (result) {
                console.log(`[Startup] Missed rollover check: Rollover caught up for date ${result.date}.`);
            }
            break;
        } catch (err) {
            const errMsg = err.message || (err.details ? err.details : String(err));
            if (attempt < maxRetries) {
                console.warn(`[Startup] Missed rollover check attempt ${attempt} failed (${errMsg}). Retrying in 5 seconds...`);
                await new Promise(r => setTimeout(r, 5000));
            } else {
                console.error("[Startup] Missed rollover catch-up failed after retries:", errMsg);
            }
        }
    }
}, 5000);

if (process.env.NODE_ENV !== 'production' || !process.env.VERCEL) {
    const port = PORT;
    app.listen(port, "0.0.0.0", () => {
        console.log(`Server running on port ${port}`);
    });
}

module.exports = app;