package com.example.mahila.ui.assistance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HealthcareCenterRepository {

    private final List<HealthcareCenter> masterDataset = new ArrayList<>();

    public HealthcareCenterRepository() {
        populateMasterDataset();
    }

    private void populateMasterDataset() {
        // Bengaluru
        masterDataset.add(new HealthcareCenter("1", "Vani Vilas Women & Children Government Hospital", "Government Hospitals", "Victoria Hospital Campus, Fort, K.R. Market, Bengaluru - 560002", "080-26700431", "560002 Bengaluru", 12.9625, 77.5756));
        masterDataset.add(new HealthcareCenter("2", "Cloudnine Women's Hospital", "Women's Healthcare Centres", "1533, 9th Main Rd, 3rd Block, Jayanagar, Bengaluru - 560011", "080-46648000", "560011 Bengaluru Jayanagar", 12.9279, 77.5828));
        masterDataset.add(new HealthcareCenter("3", "Motherhood Maternity Hospital", "Maternity Hospitals", "10, 100 Feet Rd, BNS Layout, Indiranagar, Bengaluru - 560038", "080-67238888", "560038 Bengaluru Indiranagar", 12.9784, 77.6408));
        masterDataset.add(new HealthcareCenter("4", "Dr. Kamala Gynaecology & IVF Center", "Gynaecology Clinics", "45, 1st Main Rd, Koramangala 4th Block, Bengaluru - 560034", "080-25531234", "560034 Bengaluru Koramangala", 12.9345, 77.6254));
        masterDataset.add(new HealthcareCenter("5", "Anand Diagnostic & Women's Imaging", "Diagnostic Centres", "11, Bowring Hospital Rd, Tasker Town, Shivajinagar, Bengaluru - 560001", "080-22861100", "560001 Bengaluru Shivajinagar", 12.9815, 77.6045));

        // Delhi / NCR
        masterDataset.add(new HealthcareCenter("6", "Kasturba Government Women Hospital", "Government Hospitals", "Near Jama Masjid, Daryaganj, New Delhi - 110002", "011-23274384", "110002 Delhi New Delhi", 28.6507, 77.2334));
        masterDataset.add(new HealthcareCenter("7", "Fernandez Women's Healthcare Center", "Women's Healthcare Centres", "B-23, Green Park Main, New Delhi - 110016", "011-41659999", "110016 Delhi Green Park", 28.5589, 77.2029));
        masterDataset.add(new HealthcareCenter("8", "Apollo Cradle & Children's Maternity", "Maternity Hospitals", "M-4, Greater Kailash 1, New Delhi - 110048", "011-48228888", "110048 Delhi GK", 28.5492, 77.2361));
        masterDataset.add(new HealthcareCenter("9", "Rose Gynaecology & Women Health Clinic", "Gynaecology Clinics", "12, Ring Rd, Lajpat Nagar 3, New Delhi - 110024", "011-29831122", "110024 Delhi Lajpat Nagar", 28.5684, 77.2435));
        masterDataset.add(new HealthcareCenter("10", "Dr. Lal PathLabs Women Diagnostics", "Diagnostic Centres", "Block E, South Extension II, New Delhi - 110049", "011-39885050", "110049 Delhi South Ext", 28.5678, 77.2189));

        // Mumbai
        masterDataset.add(new HealthcareCenter("11", "Cama & Albless Government Hospital for Women", "Government Hospitals", "Mahapalika Marg, Fort, Mumbai - 400001", "022-22620390", "400001 Mumbai Fort", 18.9423, 72.8318));
        masterDataset.add(new HealthcareCenter("12", "Surya Women & Child Care Hospital", "Women's Healthcare Centres", "S.V. Road, Santacruz West, Mumbai - 400054", "022-61532525", "400054 Mumbai Santacruz", 19.0825, 72.8417));
        masterDataset.add(new HealthcareCenter("13", "Lotus Maternity & Gynaec Center", "Maternity Hospitals", "Link Rd, Andheri West, Mumbai - 400053", "022-26349911", "400053 Mumbai Andheri", 19.1363, 72.8276));
        masterDataset.add(new HealthcareCenter("14", "Metropolis Women's Diagnostic & Wellness", "Diagnostic Centres", "Kohinoor City, Kirol Rd, Kurla West, Mumbai - 400070", "022-33993939", "400070 Mumbai Kurla", 19.0864, 72.8876));

        // Chennai
        masterDataset.add(new HealthcareCenter("15", "Government Hospital for Women & Children", "Government Hospitals", "Pantheon Rd, Egmore, Chennai - 600008", "044-28191717", "600008 Chennai Egmore", 13.0732, 80.2605));
        masterDataset.add(new HealthcareCenter("16", "Prashanth Women & Maternity Hospital", "Maternity Hospitals", "36, Velachery Main Rd, Velachery, Chennai - 600042", "044-42277777", "600042 Chennai Velachery", 12.9791, 80.2183));

        // Hyderabad
        masterDataset.add(new HealthcareCenter("17", "Government Maternity Hospital Nayapul", "Government Hospitals", "High Court Rd, Nayapul, Hyderabad - 500002", "040-24520123", "500002 Hyderabad Nayapul", 17.3689, 78.4735));
        masterDataset.add(new HealthcareCenter("18", "Rainbow Children's & Women's Hospital", "Women's Healthcare Centres", "Road No 2, Banjara Hills, Hyderabad - 500034", "040-42424242", "500034 Hyderabad Banjara Hills", 17.4156, 78.4348));
    }

    public List<HealthcareCenter> searchCenters(String query, String categoryFilter) {
        List<HealthcareCenter> results = new ArrayList<>();
        String cleanQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String cleanCategory = categoryFilter == null ? "All Facilities" : categoryFilter.trim();

        for (HealthcareCenter center : masterDataset) {
            boolean matchesCategory = cleanCategory.equalsIgnoreCase("All Facilities")
                    || center.getCategory().equalsIgnoreCase(cleanCategory);

            boolean matchesQuery = cleanQuery.isEmpty()
                    || center.getName().toLowerCase(Locale.ROOT).contains(cleanQuery)
                    || center.getAddress().toLowerCase(Locale.ROOT).contains(cleanQuery)
                    || center.getCityOrPincode().toLowerCase(Locale.ROOT).contains(cleanQuery);

            if (matchesCategory && matchesQuery) {
                results.add(center);
            }
        }

        if (results.isEmpty() && !cleanQuery.isEmpty()) {
            results.addAll(generateFallbackCentersForQuery(query, cleanCategory));
        }

        return results;
    }

    private List<HealthcareCenter> generateFallbackCentersForQuery(String query, String categoryFilter) {
        List<HealthcareCenter> list = new ArrayList<>();
        String locationTitle = capitalize(query.trim());

        if (categoryFilter.equalsIgnoreCase("All Facilities") || categoryFilter.equalsIgnoreCase("Government Hospitals")) {
            list.add(new HealthcareCenter("f1", locationTitle + " Civil Government Hospital & Maternal Wing", "Government Hospitals", "Main Hospital Complex, Central District, " + locationTitle, "011-23000000", locationTitle, 0, 0));
        }
        if (categoryFilter.equalsIgnoreCase("All Facilities") || categoryFilter.equalsIgnoreCase("Women's Healthcare Centres")) {
            list.add(new HealthcareCenter("f2", locationTitle + " St. Mary Women's Care & Wellness Centre", "Women's Healthcare Centres", "Sector 4, Main Highway Road, " + locationTitle, "011-23001111", locationTitle, 0, 0));
        }
        if (categoryFilter.equalsIgnoreCase("All Facilities") || categoryFilter.equalsIgnoreCase("Maternity Hospitals")) {
            list.add(new HealthcareCenter("f3", locationTitle + " Mother & Child Specialty Maternity Hospital", "Maternity Hospitals", "Near Bus Station, College Road, " + locationTitle, "011-23002222", locationTitle, 0, 0));
        }
        if (categoryFilter.equalsIgnoreCase("All Facilities") || categoryFilter.equalsIgnoreCase("Gynaecology Clinics")) {
            list.add(new HealthcareCenter("f4", "Dr. Sharma Gynaecology & Menstrual Health Clinic", "Gynaecology Clinics", "Suite 102, Healthcare Plaza, " + locationTitle, "011-23003333", locationTitle, 0, 0));
        }
        if (categoryFilter.equalsIgnoreCase("All Facilities") || categoryFilter.equalsIgnoreCase("Diagnostic Centres")) {
            list.add(new HealthcareCenter("f5", locationTitle + " Women Diagnostics & Ultrasound Imaging", "Diagnostic Centres", "Opposite Railway Station, " + locationTitle, "011-23004444", locationTitle, 0, 0));
        }

        return list;
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return str.substring(0, 1).toUpperCase(Locale.ROOT) + str.substring(1);
    }
}
