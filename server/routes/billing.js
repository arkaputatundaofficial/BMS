const express = require("express");
const router = express.Router();
const PDFDocument = require("pdfkit");
const { authenticate, requireRole } = require("../middleware/auth");
const xlsx = require("xlsx");
const { encodeBillId } = require("../utils/billId");

router.use(authenticate);

// GET /api/billing/config
router.get("/config", async (req, res) => {
    try {
        const { data, error } = await req.supabase
            .from("billing_config")
            .select("*")
            .eq("id", 1)
            .single();
        if (error) throw error;
        res.status(200).json(data);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// PUT /api/billing/config (Admin only)
router.put("/config", requireRole('admin'), async (req, res) => {
    try {
        const { coin_earning_ratio, coin_redemption_ratio, global_discount_percent } = req.body;
        
        // Validation: prevent negative values
        if (coin_earning_ratio !== undefined && parseFloat(coin_earning_ratio) <= 0) {
            return res.status(400).json({ error: "Coin earning ratio must be positive" });
        }
        if (coin_redemption_ratio !== undefined && parseFloat(coin_redemption_ratio) <= 0) {
            return res.status(400).json({ error: "Coin redemption ratio must be positive" });
        }
        if (global_discount_percent !== undefined && parseFloat(global_discount_percent) < 0) {
            return res.status(400).json({ error: "Global discount percentage cannot be negative" });
        }

        const updateData = {};
        if (coin_earning_ratio !== undefined) updateData.coin_earning_ratio = parseFloat(coin_earning_ratio);
        if (coin_redemption_ratio !== undefined) updateData.coin_redemption_ratio = parseFloat(coin_redemption_ratio);
        if (global_discount_percent !== undefined) updateData.global_discount_percent = parseFloat(global_discount_percent);

        const { data, error } = await req.supabase
            .from("billing_config")
            .update(updateData)
            .eq("id", 1)
            .select()
            .single();

        if (error) throw error;
        res.status(200).json(data);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// GET /api/billing/customers
router.get("/customers", async (req, res) => {
    try {
        const { data, error } = await req.supabase
            .from("customers")
            .select("*")
            .order("created_at", { ascending: false });
        if (error) throw error;
        res.status(200).json(data);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// GET /api/billing/customers/search
router.get("/customers/search", async (req, res) => {
    try {
        const { q } = req.query;
        if (!q) {
            return res.status(400).json({ error: "Search query required" });
        }
        const { data, error } = await req.supabase
            .from("customers")
            .select("*")
            .or(`phone.ilike.%${q}%,name.ilike.%${q}%`);
        if (error) throw error;
        res.status(200).json(data);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// GET /api/billing/customers/id/:id
router.get("/customers/id/:id", async (req, res) => {
    try {
        const { data: customer, error } = await req.supabase
            .from("customers")
            .select("*")
            .eq("id", req.params.id)
            .single();

        if (error) {
            if (error.code === 'PGRST116') { // Not found
                return res.status(404).json({ error: "Customer not found" });
            }
            throw error;
        }

        const { data: config } = await req.supabase
            .from("billing_config")
            .select("*")
            .eq("id", 1)
            .single();

        res.status(200).json({
            ...customer,
            coins_balance: customer.coins_balance || 0,
            config: {
                coin_earning_ratio: config ? parseFloat(config.coin_earning_ratio) : 50,
                coin_redemption_ratio: config ? parseFloat(config.coin_redemption_ratio) : 1,
                global_discount_percent: config ? parseFloat(config.global_discount_percent) : 10
            }
        });
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// POST /api/billing/customers
router.post("/customers", async (req, res) => {
    try {
        const { phone, name, gender, coins_balance } = req.body;
        if (!phone) {
            return res.status(400).json({ error: "phone is required" });
        }

        const { data, error } = await req.supabase
            .from("customers")
            .insert([{ 
                phone, 
                name: name || null, 
                gender: gender || null, 
                coins_balance: coins_balance !== undefined ? parseFloat(coins_balance) : 0 
            }])
            .select()
            .single();

        if (error) throw error;
        res.status(201).json(data);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// PUT /api/billing/customers/:id
router.put("/customers/:id", async (req, res) => {
    try {
        const { name, phone, gender, coins_balance } = req.body;

        const updateData = {};
        if (name !== undefined) updateData.name = name;
        if (phone !== undefined) updateData.phone = phone;
        if (gender !== undefined) updateData.gender = gender;
        if (coins_balance !== undefined) updateData.coins_balance = parseFloat(coins_balance);

        const { data, error } = await req.supabase
            .from("customers")
            .update(updateData)
            .eq("id", req.params.id)
            .select()
            .single();

        if (error) throw error;
        res.status(200).json(data);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// DELETE /api/billing/customers/:id
router.delete("/customers/:id", async (req, res) => {
    try {
        const { error } = await req.supabase
            .from("customers")
            .delete()
            .eq("id", req.params.id);
        if (error) throw error;
        res.status(200).json({ success: true, message: "Customer deleted successfully" });
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});

// POST /api/billing/invoices
router.post("/invoices", async (req, res) => {
    try {
        const { customer_id, customer_phone, items, payment_mode, coins_redeemed, additional_discount, customer_name, customer_gender } = req.body;
        // items: [{item_type, item_id, qty}]
        if (!customer_phone || !items || !items.length || !payment_mode) {
            return res.status(400).json({ error: "Missing required fields" });
        }

        // 1. Get or create customer
        let customer;
        if (customer_id) {
            const { data: cust, error: customerError } = await req.supabase
                .from("customers")
                .select("*")
                .eq("id", customer_id)
                .single();
                
            if (customerError) {
                return res.status(404).json({ error: "Customer not found by ID" });
            }
            customer = cust;

            const updateFields = {};
            if (!customer.name && customer_name) updateFields.name = customer_name;
            if (!customer.gender && customer_gender) updateFields.gender = customer_gender;
            if (Object.keys(updateFields).length > 0) {
                const { data: updatedCustomer } = await req.supabase
                    .from("customers")
                    .update(updateFields)
                    .eq("id", customer.id)
                    .select()
                    .single();
                if (updatedCustomer) {
                    customer = updatedCustomer;
                }
            }
        } else {
            // Auto-create customer
            const { data: newCustomer, error: createError } = await req.supabase
                .from("customers")
                .insert([{ 
                    phone: customer_phone, 
                    name: customer_name || null, 
                    gender: customer_gender || null, 
                    coins_balance: 0 
                }])
                .select()
                .single();
                
            if (createError) {
                return res.status(500).json({ error: "Failed to auto-create customer: " + createError.message });
            }
            customer = newCustomer;
        }

        // 2. Resolve item prices and names from server
        let subtotal = 0;
        const resolvedItems = [];
        const stockDeductions = {};
        
        for (const item of items) {
            if (item.item_type === 'product') {
                const { data: prod, error } = await req.supabase.from("products").select("*").eq("id", item.item_id).single();
                if (error || !prod) return res.status(400).json({ error: `Product ID ${item.item_id} not found` });
                
                if (!stockDeductions[prod.id]) {
                    stockDeductions[prod.id] = { current_stock: prod.stock_count, deduct_qty: 0, name: prod.name };
                }
                stockDeductions[prod.id].deduct_qty += item.qty;
                
                if (stockDeductions[prod.id].current_stock < stockDeductions[prod.id].deduct_qty) {
                    return res.status(400).json({ error: `Insufficient stock for ${prod.name}` });
                }
                
                const lineTotal = prod.price * item.qty;
                subtotal += lineTotal;
                
                resolvedItems.push({
                    item_type: 'product',
                    item_id: prod.id,
                    item_name: prod.name,
                    qty: item.qty,
                    unit_price: prod.price,
                    line_total: lineTotal
                });
                
            } else if (item.item_type === 'service') {
                const { data: serv, error } = await req.supabase.from("services").select('*, service_products(product_id, quantity, products(*))').eq("id", item.item_id).single();
                if (error || !serv) return res.status(400).json({ error: `Service ID ${item.item_id} not found` });
                
                if (serv.service_products) {
                    for (const sp of serv.service_products) {
                        if (sp.products) {
                            const prod = sp.products;
                            if (!stockDeductions[prod.id]) {
                                stockDeductions[prod.id] = { current_stock: prod.stock_count, deduct_qty: 0, name: prod.name };
                            }
                            stockDeductions[prod.id].deduct_qty += sp.quantity * item.qty;
                            if (stockDeductions[prod.id].current_stock < stockDeductions[prod.id].deduct_qty) {
                                return res.status(400).json({ error: `Insufficient stock for ${prod.name} (required for service ${serv.name})` });
                            }
                        }
                    }
                }
                
                const lineTotal = serv.price * item.qty;
                subtotal += lineTotal;
                
                resolvedItems.push({
                    item_type: 'service',
                    item_id: serv.id,
                    item_name: serv.name,
                    qty: item.qty,
                    unit_price: serv.price,
                    line_total: lineTotal
                });
            } else {
                return res.status(400).json({ error: "Invalid item type" });
            }
        }

        // 3. Fetch Billing Config and Calculate Discounts
        const { data: config } = await req.supabase
            .from("billing_config")
            .select("*")
            .eq("id", 1)
            .single();

        const coinEarningRatio = config ? parseFloat(config.coin_earning_ratio) : 50;
        const coinRedemptionRatio = config ? parseFloat(config.coin_redemption_ratio) : 1;
        const globalDiscountPercent = config ? parseFloat(config.global_discount_percent) : 10;

        // Apply Global Percentage Discount
        const percentageDiscountAmount = (subtotal * globalDiscountPercent) / 100;

        // Apply Coin Redemption (subject to 50% cap of original subtotal)
        const coinsToRedeem = parseInt(coins_redeemed) || 0;
        if (coinsToRedeem < 0) {
            return res.status(400).json({ error: "Coins redeemed cannot be negative" });
        }
        if (coinsToRedeem > (customer.coins_balance || 0)) {
            return res.status(400).json({ error: `Insufficient coin balance. Customer has ${customer.coins_balance || 0} coins.` });
        }

        let coinDiscountAmount = coinsToRedeem * coinRedemptionRatio;
        const maxCoinDiscount = 0.5 * subtotal;
        if (coinDiscountAmount > maxCoinDiscount) {
            coinDiscountAmount = maxCoinDiscount;
        }
        const finalCoinsRedeemed = Math.ceil(coinDiscountAmount / coinRedemptionRatio);
        coinDiscountAmount = finalCoinsRedeemed * coinRedemptionRatio;

        // Apply Additional Custom Discount (manual)
        const additionalDiscountAmount = parseFloat(additional_discount) || 0;
        if (additionalDiscountAmount < 0) {
            return res.status(400).json({ error: "Additional discount cannot be negative" });
        }

        // Final Payable Total Calculation
        let total = subtotal - percentageDiscountAmount - coinDiscountAmount - additionalDiscountAmount;
        if (total < 0) {
            total = 0;
        }

        // Calculate earned coins based on the final total
        const coinsEarned = Math.floor(total / coinEarningRatio);

        // --- Database Writes ---
        // 5. Insert Invoice
        const coinsLogString = `${finalCoinsRedeemed > 0 ? "-" + finalCoinsRedeemed : ""}${finalCoinsRedeemed > 0 && coinsEarned > 0 ? ", " : ""}${coinsEarned > 0 ? "+" + coinsEarned : ""}`;
        
        const { data: invoice, error: invoiceError } = await req.supabase
            .from("invoices")
            .insert([{
                customer_id: customer.id,
                employee_id: req.user.id,
                subtotal,
                discount: percentageDiscountAmount + coinDiscountAmount + additionalDiscountAmount,
                percentage_discount: percentageDiscountAmount,
                coin_discount: coinDiscountAmount,
                additional_discount: additionalDiscountAmount,
                total,
                payment_mode,
                items: resolvedItems,
                customer_name: customer.name || null,
                customer_phone: customer.phone,
                coins_log: coinsLogString || null
            }])
            .select()
            .single();
            
        if (invoiceError) throw invoiceError;

        // Mathematically compute alphanumeric bill ID
        const billId = encodeBillId(invoice.id);
        invoice.bill_id = billId;

        // Persist bill_id to database
        try {
            await req.supabase
                .from("invoices")
                .update({ bill_id: billId })
                .eq("id", invoice.id);
        } catch (updateBillIdErr) {
            console.warn("Warning: Could not update bill_id column:", updateBillIdErr.message);
        }
        
        // 6. Deduct Stock via Update
        for (const prodId of Object.keys(stockDeductions)) {
            const deduct = stockDeductions[prodId];
            if (deduct.deduct_qty > 0) {
                const { error: updateError } = await req.supabase
                    .from('products')
                    .update({ stock_count: deduct.current_stock - deduct.deduct_qty })
                    .eq('id', prodId);
                if (updateError) throw updateError;
            }
        }
        
        // 7. Update Customer Coins Balance
        const newCoinsBalance = (customer.coins_balance || 0) - finalCoinsRedeemed + coinsEarned;
        const { error: customerCoinsUpdateError } = await req.supabase
            .from("customers")
            .update({ coins_balance: newCoinsBalance })
            .eq("id", customer.id);
            
        if (customerCoinsUpdateError) throw customerCoinsUpdateError;

        res.status(201).json(invoice);
    } catch (err) {
        res.status(500).json({ error: err.message });
    }
});



// POST /api/billing/export (Admin only)
router.post("/export", requireRole('admin'), async (req, res) => {
    try {
        const { tables, dateRange, customRange } = req.body;

        if (!tables || !tables.length) {
            return res.status(400).json({ error: "No tables specified for export" });
        }

        // 1. Determine date filtering boundaries
        let startDate = null;
        let endDate = new Date();

        if (dateRange && dateRange !== 'all') {
            if (dateRange === 'last_month') {
                startDate = new Date();
                startDate.setMonth(startDate.getMonth() - 1);
            } else if (dateRange === 'last_3_months') {
                startDate = new Date();
                startDate.setMonth(startDate.getMonth() - 3);
            } else if (dateRange === 'last_6_months') {
                startDate = new Date();
                startDate.setMonth(startDate.getMonth() - 6);
            } else if (dateRange === 'last_year') {
                startDate = new Date();
                startDate.setFullYear(startDate.getFullYear() - 1);
            } else if (dateRange === 'custom' && customRange && customRange.start && customRange.end) {
                startDate = new Date(customRange.start);
                endDate = new Date(customRange.end);
            }
        }

        const wb = xlsx.utils.book_new();

        // Helper to perform query with date range if table is timestamped
        const fetchTableData = async (tableName, hasDate) => {
            let q = req.supabase.from(tableName).select("*");
            if (hasDate && startDate) {
                q = q.gte("created_at", startDate.toISOString()).lte("created_at", endDate.toISOString());
            }
            const { data, error } = await q;
            if (error) throw error;
            return data || [];
        };

        const appendSheetSafe = (wb, data, sheetName) => {
            let ws;
            if (data && data.length > 0) {
                ws = xlsx.utils.json_to_sheet(data);
            } else {
                ws = xlsx.utils.json_to_sheet([{ "System Message": "No records found in this table for the selected range." }]);
            }
            xlsx.utils.book_append_sheet(wb, ws, sheetName);
        };

        // 2. Fetch and append sheets
        if (tables.includes("users")) {
            const data = await fetchTableData("profiles", true);
            appendSheetSafe(wb, data, "Users");
        }
        if (tables.includes("customers")) {
            const data = await fetchTableData("customers", true);
            appendSheetSafe(wb, data, "Customers");
        }
        if (tables.includes("invoices")) {
            const invoices = await fetchTableData("invoices", true);
            const formattedInvoices = invoices.map(inv => {
                const copy = { ...inv };
                if (copy.items && typeof copy.items === 'object') {
                    copy.items = JSON.stringify(copy.items);
                }
                return copy;
            });
            appendSheetSafe(wb, formattedInvoices, "Invoices");
        }
        if (tables.includes("products")) {
            const data = await fetchTableData("products", false);
            appendSheetSafe(wb, data, "Products");

            const { data: categoriesData, error: catError } = await req.supabase
                .from("categories")
                .select("*");
            if (catError) throw catError;

            const formattedCategories = (categoriesData || []).map(cat => {
                return {
                    id: cat.id,
                    name: cat.name,
                    product_ids: cat.product_ids ? JSON.stringify(cat.product_ids) : "[]"
                };
            });
            appendSheetSafe(wb, formattedCategories, "Categories");
        }
        if (tables.includes("services")) {
            const data = await fetchTableData("services", false);
            appendSheetSafe(wb, data, "Services");

            const serviceIds = data.map(s => s.id);
            let serviceProducts = [];
            if (serviceIds.length > 0) {
                const { data: spData, error } = await req.supabase
                    .from("service_products")
                    .select("*")
                    .in("service_id", serviceIds);
                if (error) throw error;
                serviceProducts = spData || [];
            }
            appendSheetSafe(wb, serviceProducts, "Service Products");
        }
        if (tables.includes("loyalty_rules")) {
            const data = await fetchTableData("loyalty_rules", false);
            appendSheetSafe(wb, data, "Loyalty Rules");
        }

        // 3. Write Excel file to buffer and return it
        const buffer = xlsx.write(wb, { type: 'buffer', bookType: 'xlsx' });
        res.setHeader("Content-Type", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        res.setHeader("Content-Disposition", "attachment; filename=export.xlsx");
        res.send(buffer);

    } catch (err) {
        console.error("Export Error:", err);
        res.status(500).json({ error: err.message });
    }
});

module.exports = router;
