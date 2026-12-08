package com.studyworkspace.model;

public enum TopicKind {
    CHAPTER, TOPIC, SUBTOPIC;

    public String displayName() {
        switch (this) {
            case CHAPTER: return "Chapter";
            case TOPIC: return "Topic";
            default: return "Subtopic";
        }
    }

    public TopicKind childKind() {
        switch (this) {
            case CHAPTER: return TOPIC;
            case TOPIC: return SUBTOPIC;
            default: return SUBTOPIC;
        }
    }
}
