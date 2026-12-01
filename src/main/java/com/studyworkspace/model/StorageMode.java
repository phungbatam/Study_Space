package com.studyworkspace.model;

public enum StorageMode {
    REFERENCE, MANAGED;

    public String displayName() {
        return this == REFERENCE ? "Reference (link to original)" : "Managed (copy into library)";
    }
}
