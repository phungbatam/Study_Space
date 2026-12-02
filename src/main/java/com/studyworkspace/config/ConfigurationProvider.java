package com.studyworkspace.config;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

public interface ConfigurationProvider {
    String name();

    Path path();

    Map<String, Object> read() throws IOException;

    void write(Map<String, Object> data) throws IOException;

    void delete() throws IOException;
}
