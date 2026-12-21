package dev.arkaputatunda.bms.models;

import java.io.Serializable;

public class CartItem implements Serializable {
    private Object item; // Product or Service
    private int quantity;

    public CartItem(Object item, int quantity) {
        this.item = item;
        this.quantity = quantity;
    }

    public Object getItem() {
        return item;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getName() {
        if (item instanceof Product) {
            return ((Product) item).getDisplayName();
        } else if (item instanceof Service) {
            return ((Service) item).getDisplayName();
        }
        return "";
    }

    public float getPrice() {
        if (item instanceof Product) {
            return ((Product) item).getPrice() != null ? ((Product) item).getPrice() : 0f;
        } else if (item instanceof Service) {
            return ((Service) item).getPrice() != null ? ((Service) item).getPrice() : 0f;
        }
        return 0f;
    }

    public float getTotalPrice() {
        return getPrice() * quantity;
    }
}
