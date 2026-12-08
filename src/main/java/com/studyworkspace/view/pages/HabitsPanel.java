package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.model.Habit;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Badge;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;
import com.studyworkspace.view.dialogs.Dialogs;
import com.studyworkspace.view.dialogs.HabitDialog;
import com.studyworkspace.i18n.Messages;

public class HabitsPanel extends JPanel implements Refreshable {
    private final AppContext context;
    private final MainFrame frame;
    private final JPanel listBody = new JPanel(new GridBagLayout());
    private final JLabel weekLabel = Ui.subtitle("");
    private SwingWorker<List<Habit>, Void> loader;
    private boolean pending;
    private int weekOffset = 0;

    public HabitsPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setLayout(new BorderLayout());
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 24, 28));

        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setOpaque(false);
        JPanel left = new JPanel(); left.setOpaque(false); left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.add(Ui.title(Messages.tr("Habits")));
        left.add(Box.createVerticalStrut(4));
        left.add(Ui.subtitle(Messages.tr("Build consistency with small daily habits.")));
        left.add(Box.createVerticalStrut(4));
        left.add(weekLabel);
        header.add(left, BorderLayout.WEST);
        JButton prev = Ui.iconButton(Icons.get("chevron-left", 14), Messages.tr("Previous week"));
        prev.addActionListener(e -> { weekOffset--; refresh(); });
        JButton next = Ui.iconButton(Icons.get("chevron-right", 14), Messages.tr("Next week"));
        next.addActionListener(e -> { weekOffset++; refresh(); });
        JButton thisWeek = Ui.ghost(Messages.tr("This week"), null);
        thisWeek.addActionListener(e -> { weekOffset = 0; refresh(); });
        JButton add = Ui.primary(Messages.tr("New habit"), Icons.get("plus", 14));
        add.addActionListener(e -> create());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); actions.setOpaque(false);
        actions.add(prev); actions.add(thisWeek); actions.add(next); actions.add(add);
        header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        listBody.setOpaque(false);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(listBody, BorderLayout.NORTH);
        add(Ui.scroll(wrap), BorderLayout.CENTER);

        context.getEventBus().subscribe(entity -> { if (DataEvents.HABITS.equals(entity)) refresh(); });
        refresh();
    }

    @Override public void refresh() {
        if (loader != null) { pending = true; return; }
        LocalDate today = LocalDate.now();
        LocalDate ws = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(weekOffset);
        LocalDate we = ws.plusDays(6);
        String range = ws.format(DateTimeFormatter.ofPattern("dd MMM yyyy")) + " - " + we.format(DateTimeFormatter.ofPattern("dd MMM yyyy"));
        weekLabel.setText((weekOffset == 0 ? Messages.tr("This week") : Messages.tr("Week")) + ": " + range);
        loader = new SwingWorker<List<Habit>, Void>() {
            @Override protected List<Habit> doInBackground() { return context.getHabitService().findAll(false); }
            @Override protected void done() {
                try { render(get(), ws, today); } catch (Exception e) { /* ignore */ }
                loader = null; if (pending) { pending = false; refresh(); }
            }
        };
        loader.execute();
    }

    private void render(List<Habit> habits, LocalDate weekStart, LocalDate today) {
        listBody.removeAll();
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.weightx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.insets = new Insets(0,0,10,0);
        if (habits.isEmpty()) {
            gbc.gridy = 0;
            listBody.add(Ui.emptyState(Icons.get("check", 28, ThemeManager.muted()), Messages.tr("No habits yet"), Messages.tr("Add a habit you want to build consistency.")), gbc);
        } else {
            for (int i = 0; i < habits.size(); i++) {
                gbc.gridy = i;
                listBody.add(row(habits.get(i), weekStart, today), gbc);
            }
        }
        listBody.revalidate(); listBody.repaint();
    }

    private JComponent row(final Habit habit, LocalDate weekStart, LocalDate today) {
        RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(12, 8));

        JPanel left = new JPanel(); left.setOpaque(false); left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel name = new JLabel(habit.getName());
        name.setFont(name.getFont().deriveFont(Font.BOLD, 14f));
        name.setAlignmentX(LEFT_ALIGNMENT);
        left.add(name);
        String desc = habit.getDescription();
        if (desc != null && !desc.trim().isEmpty()) {
            JLabel d = Ui.muted(desc); d.setAlignmentX(LEFT_ALIGNMENT); left.add(Box.createVerticalStrut(2)); left.add(d);
        }
        JPanel meta = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); meta.setOpaque(false); meta.setAlignmentX(LEFT_ALIGNMENT);
        final Badge weekCountBadge = new Badge("", ThemeManager.infoBackground(), ThemeManager.infoForeground());
        meta.add(weekCountBadge);
        meta.add(new Badge(Messages.tr("Streak") + " " + habit.getCurrentStreak() + Messages.tr("days_short"),
                ThemeManager.successBackground(), ThemeManager.successForeground()));
        left.add(Box.createVerticalStrut(6)); left.add(meta);
        card.add(left, BorderLayout.WEST);

        JPanel days = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        days.setOpaque(false);
        String[] labels = {"Mon","Tue","Wed","Thu","Fri","Sat","Sun"};
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("dd/MM");
        int doneCount = 0;
        for (int i = 0; i < 7; i++) {
            final LocalDate day = weekStart.plusDays(i);
            boolean done = context.getHabitService().isCompleted(habit.getId(), day);
            if (done) doneCount++;
            boolean isToday = day.equals(today);
            boolean future = day.isAfter(today);
            JPanel cell = new JPanel(new BorderLayout());
            cell.setOpaque(false);
            JLabel dl = new JLabel("<html><center>" + labels[i] + "<br><span style='font-size:9px'>" + day.format(dayFmt) + "</span></center></html>", SwingConstants.CENTER);
            dl.setFont(dl.getFont().deriveFont(10f));
            dl.setForeground(isToday ? ThemeManager.accent() : ThemeManager.muted());
            final JCheckBox cb = new JCheckBox();
            cb.setSelected(done);
            cb.setEnabled(!future);
            cb.setOpaque(false);
            cb.setHorizontalAlignment(SwingConstants.CENTER);
            cb.addActionListener(e -> {
                try { context.getHabitService().setCompleted(habit.getId(), day, cb.isSelected()); }
                catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
            });
            cell.add(dl, BorderLayout.NORTH);
            cell.add(cb, BorderLayout.CENTER);
            days.add(cell);
        }
        weekCountBadge.setText(doneCount + "/" + habit.getTargetPerWeek() + " " + Messages.tr("this week"));
        card.add(days, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0)); actions.setOpaque(false);
        JButton edit = Ui.iconButton(Icons.get("edit", 14), Messages.tr("Edit"));
        edit.addActionListener(e -> edit(habit));
        JButton del = Ui.iconButton(Icons.get("trash", 14), Messages.tr("Delete"));
        del.addActionListener(e -> delete(habit));
        actions.add(edit); actions.add(del);
        card.add(actions, BorderLayout.EAST);
        return card;
    }

    private void create() {
        Habit h = HabitDialog.open(this, null);
        if (h == null) return;
        try { context.getHabitService().save(h); frame.showNotification(Messages.tr("Habit created"), false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void edit(Habit habit) {
        Habit copy = context.getHabitService().findById(habit.getId());
        Habit edited = HabitDialog.open(this, copy);
        if (edited == null) return;
        try { context.getHabitService().save(edited); frame.showNotification(Messages.tr("Habit saved"), false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }

    private void delete(Habit habit) {
        if (!Dialogs.confirm(this, Messages.tr("Delete habit"), Messages.tr("Delete") + " \"" + habit.getName() + "\"?")) return;
        try { context.getHabitService().delete(habit.getId()); frame.showNotification(Messages.tr("Habit deleted"), false); }
        catch (RuntimeException ex) { Dialogs.error(this, ex.getMessage()); }
    }
}
