package dev.arkaputatunda.bms.models;

import java.util.List;

public class InvoiceRequest {
    private String customer_id;
    private String customer_phone;
    private String payment_mode;
    private List<Item> items;
    private int coins_redeemed;
    private double additional_discount;
    private String customer_name;
    private String customer_gender;

    public InvoiceRequest(String customer_phone, String payment_mode, List<Item> items) {
        this.customer_id = null;
        this.customer_phone = customer_phone;
        this.payment_mode = payment_mode;
        this.items = items;
        this.coins_redeemed = 0;
        this.additional_discount = 0.0;
        this.customer_name = null;
        this.customer_gender = null;
    }

    public InvoiceRequest(String customer_id, String customer_phone, String payment_mode, List<Item> items, int coins_redeemed, double additional_discount, String customer_name, String customer_gender) {
        this.customer_id = customer_id;
        this.customer_phone = customer_phone;
        this.payment_mode = payment_mode;
        this.items = items;
        this.coins_redeemed = coins_redeemed;
        this.additional_discount = additional_discount;
        this.customer_name = customer_name;
        this.customer_gender = customer_gender;
    }

    public static class Item {
        private String item_type;
        private long item_id;
        private int qty;

        public Item(String item_type, long item_id, int qty) {
            this.item_type = item_type;
            this.item_id = item_id;
            this.qty = qty;
        }
    }
}
