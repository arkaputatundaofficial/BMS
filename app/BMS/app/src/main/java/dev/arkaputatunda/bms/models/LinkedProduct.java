package dev.arkaputatunda.bms.models;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class LinkedProduct implements Serializable {
    @SerializedName("product_id")
    private long productId;
    
    @SerializedName("quantity")
    private int quantity;
    
    @SerializedName("products")
    private Product product;

    public LinkedProduct(long productId, int quantity, Product product) {
        this.productId = productId;
        this.quantity = quantity;
        this.product = product;
        if (this.productId <= 0 && product != null) {
            this.productId = product.getId();
        }
    }

    public long getProductId() {
        if (productId <= 0 && product != null) {
            return product.getId();
        }
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
        if (product != null && this.productId <= 0) {
            this.productId = product.getId();
        }
    }
}
