package com.studyworkspace.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ConfigurationProfileManager {
    public static final String DEFAULT_PROFILE = "default";

    private final ConfigurationManager manager;

    ConfigurationProfileManager(ConfigurationManager manager) {
        this.manager = manager;
    }

    public String active() {
        return manager.activeProfile();
    }

    public boolean isDefaultActive() {
        return manager.isDefaultProfile();
    }

    public List<ProfileInfo> profiles() {
        List<ProfileInfo> result = new ArrayList<ProfileInfo>();
        String active = manager.activeProfile();
        for (String id : manager.listProfiles()) {
            result.add(new ProfileInfo(id, id.equals(active), manager.profileExists(id), manager.profilePath(id)));
        }
        return result;
    }

    public boolean exists(String id) {
        return manager.profileExists(id);
    }

    public void switchTo(String id) {
        manager.switchProfile(id);
    }

    public void create(String id) {
        manager.createProfile(id);
    }

    public void duplicate(String source, String id) {
        manager.duplicateProfile(source, id);
    }

    public void rename(String id, String newId) {
        manager.renameProfile(id, newId);
    }

    public void delete(String id) {
        manager.deleteProfile(id);
    }

    public void exportProfile(String id, Path target) {
        manager.exportProfile(id, target);
    }

    public void importProfile(Path source, String id) {
        manager.importProfile(source, id);
    }

    public void exportBundle(Path target) {
        manager.exportBundle(target);
    }

    public void importBundle(Path source) {
        manager.importBundle(source);
    }

    public Path profileFile(String id) {
        return manager.profilePath(id);
    }

    public static final class ProfileInfo {
        private final String id;
        private final boolean active;
        private final boolean exists;
        private final Path path;

        ProfileInfo(String id, boolean active, boolean exists, Path path) {
            this.id = id;
            this.active = active;
            this.exists = exists;
            this.path = path;
        }

        public String id() {
            return id;
        }

        public boolean active() {
            return active;
        }

        public boolean exists() {
            return exists;
        }

        public Path path() {
            return path;
        }

        public boolean isDefault() {
            return DEFAULT_PROFILE.equals(id);
        }

        @Override
        public String toString() {
            return id;
        }
    }
}
