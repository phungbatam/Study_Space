package com.studyworkspace.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CommandRegistry {
    private final Map<String, Command> commands = new LinkedHashMap<String, Command>();

    public void register(Command command) {
        if (command == null) {
            return;
        }
        commands.put(command.id(), command);
    }

    public void registerAll(Iterable<Command> items) {
        if (items == null) {
            return;
        }
        for (Command command : items) {
            register(command);
        }
    }

    public boolean unregister(String id) {
        return commands.remove(id) != null;
    }

    public Command get(String id) {
        return commands.get(id);
    }

    public boolean contains(String id) {
        return commands.containsKey(id);
    }

    public List<Command> commands() {
        return Collections.unmodifiableList(new ArrayList<Command>(commands.values()));
    }

    public List<Command> search(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Scored> scored = new ArrayList<Scored>();
        for (Command command : commands.values()) {
            int score = score(command, needle);
            if (score >= 0) {
                scored.add(new Scored(command, score));
            }
        }
        Collections.sort(scored, (left, right) -> {
            int byScore = Integer.compare(left.score, right.score);
            if (byScore != 0) {
                return byScore;
            }
            int byCategory = left.command.category().compareToIgnoreCase(right.command.category());
            if (byCategory != 0) {
                return byCategory;
            }
            return left.command.title().compareToIgnoreCase(right.command.title());
        });
        List<Command> result = new ArrayList<Command>(scored.size());
        for (Scored item : scored) {
            result.add(item.command);
        }
        return result;
    }

    public boolean execute(String id) {
        Command command = commands.get(id);
        if (command == null || !command.isEnabled()) {
            return false;
        }
        try {
            command.run();
            return true;
        } catch (RuntimeException e) {
            System.err.println("Command '" + id + "' failed: " + e.getMessage());
            return false;
        }
    }

    private int score(Command command, String needle) {
        if (needle.isEmpty()) {
            return 1;
        }
        String title = command.title().toLowerCase(Locale.ROOT);
        String category = command.category().toLowerCase(Locale.ROOT);
        String description = command.description().toLowerCase(Locale.ROOT);
        String keywords = command.keywords().toLowerCase(Locale.ROOT);
        String id = command.id().toLowerCase(Locale.ROOT);
        if (title.equals(needle)) {
            return 0;
        }
        if (title.startsWith(needle)) {
            return 1;
        }
        if (title.contains(needle)) {
            return 2;
        }
        if (category.contains(needle)) {
            return 4;
        }
        if (keywords.contains(needle)) {
            return 5;
        }
        if (description.contains(needle)) {
            return 6;
        }
        if (id.contains(needle)) {
            return 7;
        }
        String combined = title + " " + category + " " + keywords + " " + description;
        String[] tokens = needle.split("\\s+");
        for (String token : tokens) {
            if (!token.isEmpty() && !combined.contains(token)) {
                return -1;
            }
        }
        return 8;
    }

    private static final class Scored {
        final Command command;
        final int score;

        Scored(Command command, int score) {
            this.command = command;
            this.score = score;
        }
    }
}
