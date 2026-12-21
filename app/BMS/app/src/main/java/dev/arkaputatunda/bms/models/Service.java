package dev.arkaputatunda.bms.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

public class Service implements Serializable {

    private long id;
    private String name;
    private Float price;

    @SerializedName(value = "is_active")
    private boolean active;

    @SerializedName("service_products")
    private java.util.List<LinkedProduct> service_products;

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Float getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    public String getDisplayName() {
        return name != null && !name.isEmpty() ? name : "Unnamed Service";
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

    public void setActive(boolean active) {
        this.active = active;
    }

    public java.util.List<LinkedProduct> getServiceProducts() {
        return service_products;
    }

    public void setServiceProducts(java.util.List<LinkedProduct> service_products) {
        this.service_products = service_products;
    }

    public java.util.List<LinkedProduct> getLinkedProducts() {
        return service_products;
    }

    public void setLinkedProducts(java.util.List<LinkedProduct> linkedProducts) {
        this.service_products = linkedProducts;
    }
}
