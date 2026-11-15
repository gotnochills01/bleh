package com.example.mahila;

import android.content.ContentValues;

import org.junit.Test;

import static org.junit.Assert.*;

public class AuthSessionTest {

    @Test
    public void testExistingUserLoginPreservesSavedPasswordAndAge() {
        DatabaseHelper.LoginUserUpdate update = DatabaseHelper.buildUserUpdateForLogin(
                "Jane",
                "jane@example.com",
                "",
                0,
                "saved-password",
                28
        );

        assertEquals("Jane", update.getName());
        assertEquals("saved-password", update.getPassword());
        assertEquals(28, update.getAge());
    }

    @Test
    public void testCurrentUserEmailFallsBackToSessionEmail() {
        assertEquals("session@example.com", AppPreferences.resolveCurrentUserEmail("", "session@example.com"));
        assertEquals("saved@example.com", AppPreferences.resolveCurrentUserEmail("saved@example.com", "session@example.com"));
    }

    @Test
    public void testPhysicalDebugDeviceUsesUsbReverseLoopback() {
        assertEquals("http://127.0.0.1:8080/", BuildConfig.BACKEND_BASE_URL);
    }
}
