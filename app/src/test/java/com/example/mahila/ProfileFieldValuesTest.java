package com.example.mahila;

import com.example.mahila.utils.ProfileFieldValues;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ProfileFieldValuesTest {
    @Test public void missingValuesBecomeEmptyForInputsAndKeepHintsVisible() {
        assertEquals("", ProfileFieldValues.forDisplay(null));
        assertEquals("", ProfileFieldValues.forDisplay(""));
        assertEquals("", ProfileFieldValues.forDisplay("   "));
        assertEquals("", ProfileFieldValues.forDisplay(" null "));
        assertEquals("", ProfileFieldValues.forDisplay("UNDEFINED"));
    }

    @Test public void realSavedValuesAreTrimmedAndPreserved() {
        assertEquals("O+", ProfileFieldValues.forDisplay(" O+ "));
        assertEquals("Pune", ProfileFieldValues.merge("undefined", "Pune"));
        assertEquals("1998-04-12", ProfileFieldValues.merge(null, "1998-04-12"));
        assertEquals("New City", ProfileFieldValues.merge(" New City ", "Pune"));
    }

    @Test public void emptyFieldsAreOmittedFromUpdatesInsteadOfErasingSavedData() {
        assertNull(ProfileFieldValues.forUpdate(null));
        assertNull(ProfileFieldValues.forUpdate(" null "));
        assertNull(ProfileFieldValues.forUpdate("Undefined"));
        assertEquals("Pune", ProfileFieldValues.forUpdate(" Pune "));
    }
}
