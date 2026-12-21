package dev.arkaputatunda.bms.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

public class Product implements Serializable {

    private long id;
    private String name;
    private Float price;

    @SerializedName("stock_count")
    private int stockCount;

    private String sku;
    private String barcode;

    @SerializedName("for_sale")
    private boolean forSale = true;

    @SerializedName("expiry_at")
    private String expiry_at;

    private String category;

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Float getPrice() {
        return price;
    }

    public int getStockCount() {
        return stockCount;
    }

    public String getSku() {
        return sku;
    }

    public String getBarcode() {
        return barcode;
    }

    public String getDisplayName() {
        return name != null && !name.isEmpty() ? name : "Unnamed Product";
    }

    public String getFormattedPrice() {
        if (price == null) {
            return "—";
        }
        return String.format("₹%.2f", price);
    }

    public void setId(long id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setPrice(Float price) {
        this.price = price;
    }

    public void setStockCount(int stockCount) {
        this.stockCount = stockCount;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public boolean isForSale() {
        return forSale;
    }

    public void setForSale(boolean forSale) {
        this.forSale = forSale;
    }

    public String getExpiryAt() {
        return expiry_at;
    }

    public void setExpiryAt(String expiry_at) {
        this.expiry_at = expiry_at;
    }

    public String getExpiryDate() {
        return expiry_at;
    }

    public void setExpiryDate(String expiryDate) {
        this.expiry_at = expiryDate;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public boolean isExpired() {
        if (expiry_at == null || expiry_at.trim().isEmpty()) {
            return false;
        }
        try {
            String clean = expiry_at.trim();
            if (clean.contains("T")) {
                clean = clean.substring(0, clean.indexOf("T"));
            }
            String[] parts = clean.split("-");
            if (parts.length >= 2) {
                int year = Integer.parseInt(parts[0]);
                int month = Integer.parseInt(parts[1]);
                int day = parts.length >= 3 ? Integer.parseInt(parts[2]) : 1;

                java.util.Calendar expiryCal = java.util.Calendar.getInstance();
                expiryCal.set(java.util.Calendar.YEAR, year);
                expiryCal.set(java.util.Calendar.MONTH, month - 1);
                if (parts.length == 2 || day == 1) {
                    expiryCal.set(java.util.Calendar.DAY_OF_MONTH, expiryCal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH));
                } else {
                    expiryCal.set(java.util.Calendar.DAY_OF_MONTH, day);
                }
                expiryCal.set(java.util.Calendar.HOUR_OF_DAY, 23);
                expiryCal.set(java.util.Calendar.MINUTE, 59);
                expiryCal.set(java.util.Calendar.SECOND, 59);
                expiryCal.set(java.util.Calendar.MILLISECOND, 999);

                return java.util.Calendar.getInstance().after(expiryCal);
            }
        } catch (Exception ignored) {}
        return false;
    }

    public String getFormattedExpiryDate() {
        if (expiry_at == null || expiry_at.trim().isEmpty()) {
            return "";
        }
        try {
            String clean = expiry_at.trim();
            if (clean.contains("T")) {
                clean = clean.substring(0, clean.indexOf("T"));
            }
            java.text.SimpleDateFormat dbFormat = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
            java.text.SimpleDateFormat displayFormat = new java.text.SimpleDateFormat("MMM yyyy", java.util.Locale.US);
            java.util.Date date = dbFormat.parse(clean);
            if (date != null) {
                return displayFormat.format(date);
            }
        } catch (Exception ignored) {}
        return expiry_at;
    }
}
