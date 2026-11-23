package com.example.mahila.ui.assistance;

public class HealthcareCenter {
    private final String id;
    private final String name;
    private final String category;
    private final String address;
    private final String phone;
    private final String cityOrPincode;
    private final double latitude;
    private final double longitude;

    public HealthcareCenter(String id, String name, String category, String address, String phone, String cityOrPincode, double latitude, double longitude) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.address = address;
        this.phone = phone;
        this.cityOrPincode = cityOrPincode;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public String getCityOrPincode() { return cityOrPincode; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
}
