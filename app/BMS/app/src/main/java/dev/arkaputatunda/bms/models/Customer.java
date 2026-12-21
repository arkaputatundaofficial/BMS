package dev.arkaputatunda.bms.models;

import java.io.Serializable;

public class Customer implements Serializable {
    private String id;
    private String name;
    private String phone;
    private String gender;
    private double coins_balance;

    public Customer(String name, String phone, String gender, double coins_balance) {
        this.name = name;
        this.phone = phone;
        this.gender = gender;
        this.coins_balance = coins_balance;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public double getCoinsBalance() {
        return coins_balance;
    }

    public void setCoinsBalance(double coins_balance) {
        this.coins_balance = coins_balance;
    }

    public String getDisplayName() {
        if (name == null || name.trim().isEmpty()) {
            return phone;
        }
        return name + " (" + phone + ")";
    }
}
