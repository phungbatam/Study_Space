package com.studyworkspace.view.pages;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CancellationException;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeListener;

import com.studyworkspace.app.AppContext;
import com.studyworkspace.app.ThemeManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.i18n.Messages;
import com.studyworkspace.service.DataEvents;
import com.studyworkspace.service.MusicService;
import com.studyworkspace.service.MusicService.Ambient;
import com.studyworkspace.service.MusicService.Track;
import com.studyworkspace.service.YouTubeAudioPlayer;
import com.studyworkspace.service.YouTubeSearchService;
import com.studyworkspace.service.YouTubeSearchService.Video;
import com.studyworkspace.utils.FileUtils;
import com.studyworkspace.view.MainFrame;
import com.studyworkspace.view.components.Badge;
import com.studyworkspace.view.components.ChillVideoPanel;
import com.studyworkspace.view.components.Icons;
import com.studyworkspace.view.components.Refreshable;
import com.studyworkspace.view.components.RoundPanel;
import com.studyworkspace.view.components.Ui;

public class MusicPanel extends JPanel implements Refreshable {
    private final AppContext context;
    private final MainFrame frame;
    private final JTextField folderField = readOnlyField();
    private final JButton browseButton = Ui.ghost("Browse", Icons.get("folder", 16));
    private final JButton rescanButton = Ui.ghost("Rescan", Icons.get("search", 16));
    private final JButton openButton = Ui.ghost("Open externally", Icons.get("external", 16));

    private final DefaultListModel<Track> playlistModel = new DefaultListModel<Track>();
    private final JList<Track> playlist = new JList<Track>(playlistModel);

    private final JTextField youtubeField = new JTextField();
    private final JButton youtubeSearchButton = Ui.primary("Search YouTube", Icons.get("search", 16, java.awt.Color.WHITE));
    private final JButton youtubePlayButton = Ui.primary("Play in app", Icons.get("check", 16, java.awt.Color.WHITE));
    private final JButton youtubeStopButton = Ui.ghost("Stop playback", Icons.get("x", 14));
    private final JButton youtubeOpenButton = Ui.ghost("Open on YouTube", Icons.get("external", 16));
    private final JButton youtubeCopyButton = Ui.ghost("Copy link", Icons.get("link", 16));
    private final DefaultListModel<Video> youtubeModel = new DefaultListModel<Video>();
    private final JList<Video> youtubeResults = new JList<Video>(youtubeModel);
    private final ChillVideoPanel youtubeStage = new ChillVideoPanel();
    private final JLabel youtubeStatus = Ui.subtitle("Find music online without adding local files.");
    private String youtubeResultSummary = "Find music online without adding local files.";

    private final JLabel nowPlaying = new JLabel("No track selected");
    private final JLabel status = Ui.subtitle("Ready");
    private final JSlider progress = new JSlider(0, 100, 0);
    private final JLabel elapsed = Ui.muted("00:00");
    private final JLabel total = Ui.muted("00:00");
    private final JButton previousButton = Ui.iconButton(Icons.get("chevron-left", 18), "Previous track");
    private final JButton playButton = Ui.primary("Play", Icons.get("check", 16, java.awt.Color.WHITE));
    private final JButton stopButton = Ui.iconButton(Icons.get("x", 18), "Stop");
    private final JButton nextButton = Ui.iconButton(Icons.get("chevron-right", 18), "Next track");

    private final JSlider volume = new JSlider(0, 100, 70);
    private final JComboBox<String> repeat = new JComboBox<String>(MusicService.repeatNames());
    private final JCheckBox shuffle = new JCheckBox("Shuffle");
    private final JComboBox<String> ambientCombo = new JComboBox<String>(MusicService.ambientNames());
    private final JButton ambientStart = Ui.primary("Start sound", Icons.get("check", 16, java.awt.Color.WHITE));
    private final JButton ambientStop = Ui.ghost("Stop sound", Icons.get("x", 14));
    private final JButton focusSoundButton = Ui.ghost("Use as focus sound", Icons.get("target", 14));
    private final JComboBox<String> sleepCombo = new JComboBox<String>(
            new String[] { "Off", "15 min", "30 min", "45 min", "60 min", "90 min" });

    private final Timer uiTimer = new Timer(500, e -> updatePlayer());
    private Timer sleepTimer;
    private SwingWorker<List<Video>, Void> youtubeWorker;
    private SwingWorker<Void, Void> youtubePlayWorker;
    private int youtubePlayId;
    private int youtubeSearchId;
    private Path scannedFolder;
    private boolean updating;

    public MusicPanel(AppContext context, MainFrame frame) {
        this.context = context;
        this.frame = frame;
        setLayout(new BorderLayout(0, 18));
        setBackground(ThemeManager.surface());
        setBorder(new EmptyBorder(24, 28, 28, 28));

        nowPlaying.setFont(nowPlaying.getFont().deriveFont(Font.BOLD, 22f));

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout(0, 4));
        heading.setOpaque(false);
        heading.add(Ui.heading("Music"), BorderLayout.NORTH);
        heading.add(Ui.subtitle("Local tracks, generated focus sounds and in-app YouTube playback for a calmer study session."),
                BorderLayout.SOUTH);
        header.add(heading, BorderLayout.NORTH);
        header.add(Ui.toolbar(folderField, browseButton, rescanButton, openButton), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 18, 18));
        center.setOpaque(false);
        JTabbedPane sources = new JTabbedPane();
        sources.addTab("Local library", Ui.scroll(playlist));
        sources.addTab("YouTube", buildYouTubePanel());
        center.add(Ui.card("Music sources", sources));
        JPanel side = new JPanel(new BorderLayout(0, 18));
        side.setOpaque(false);
        side.add(buildPlayerCard(), BorderLayout.CENTER);
        side.add(buildAmbientCard(), BorderLayout.SOUTH);
        center.add(side);
        add(center, BorderLayout.CENTER);

        configureControls();
        context.getEventBus().subscribe(entity -> {
            if (DataEvents.MUSIC.equals(entity) || DataEvents.SETTINGS.equals(entity)) {
                SwingUtilities.invokeLater(this::updatePlayer);
            }
        });
        uiTimer.start();
        refresh();
    }

    @Override
    public void refresh() {
        Path folder = AppConfig.getMusicDir();
        folderField.setText(folder.toAbsolutePath().toString());
        folderField.setCaretPosition(0);
        if (!folder.equals(scannedFolder) || playlistModel.isEmpty()) {
            loadPlaylist(folder);
            scannedFolder = folder;
        }
        updating = true;
        try {
            volume.setValue(context.getMusicService().volume());
            selectComboItem(repeat, context.getMusicService().repeat().name());
            shuffle.setSelected(context.getMusicService().shuffle());
            selectComboItem(ambientCombo, context.getSettingsService().get("music.focusSound", AppConfig.getFocusSound()));
        } finally {
            updating = false;
        }
        updatePlayer();
    }

    private JPanel buildPlayerCard() {
        com.studyworkspace.view.components.RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 14));
        card.add(Ui.title("Now playing"), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        JPanel labels = new JPanel(new BorderLayout(0, 4));
        labels.setOpaque(false);
        labels.add(nowPlaying, BorderLayout.NORTH);
        labels.add(status, BorderLayout.SOUTH);
        body.add(labels, BorderLayout.NORTH);

        JPanel timeline = new JPanel(new BorderLayout(8, 0));
        timeline.setOpaque(false);
        timeline.add(elapsed, BorderLayout.WEST);
        timeline.add(progress, BorderLayout.CENTER);
        timeline.add(total, BorderLayout.EAST);
        body.add(timeline, BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        controls.setOpaque(false);
        controls.add(previousButton);
        controls.add(playButton);
        controls.add(stopButton);
        controls.add(nextButton);
        body.add(controls, BorderLayout.SOUTH);

        RoundPanel art = new RoundPanel(new BorderLayout());
        art.setArc(18);
        art.setBackground(ThemeManager.accentBackground());
        art.setBorderColor(ThemeManager.strongBorder());
        art.setPreferredSize(new Dimension(104, 104));
        art.setMinimumSize(new Dimension(104, 104));
        art.add(new JLabel(Icons.get("music", 42, ThemeManager.accent()), JLabel.CENTER),
                BorderLayout.CENTER);

        JPanel player = new JPanel(new BorderLayout(16, 0));
        player.setOpaque(false);
        player.add(art, BorderLayout.WEST);
        player.add(body, BorderLayout.CENTER);
        card.add(player, BorderLayout.CENTER);

        JPanel options = new JPanel(new GridLayout(1, 3, 12, 0));
        options.setOpaque(false);
        options.add(sliderPanel("Volume", volume));
        JPanel repeatPanel = new JPanel(new BorderLayout(6, 0));
        repeatPanel.setOpaque(false);
        repeatPanel.add(Ui.muted("Repeat"), BorderLayout.WEST);
        repeatPanel.add(repeat, BorderLayout.CENTER);
        options.add(repeatPanel);
        JPanel shufflePanel = new JPanel(new BorderLayout(6, 0));
        shufflePanel.setOpaque(false);
        shufflePanel.add(shuffle, BorderLayout.CENTER);
        options.add(shufflePanel);
        card.add(options, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildAmbientCard() {
        com.studyworkspace.view.components.RoundPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 12));
        card.add(Ui.title("Focus sound generator"), BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(Ui.subtitle("Generated locally - no files or internet required."), BorderLayout.NORTH);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.setOpaque(false);
        controls.add(ambientCombo);
        controls.add(ambientStart);
        controls.add(ambientStop);
        controls.add(focusSoundButton);
        body.add(controls, BorderLayout.CENTER);
        JPanel timer = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        timer.setOpaque(false);
        timer.add(Ui.muted("Sleep timer"));
        timer.add(sleepCombo);
        body.add(timer, BorderLayout.SOUTH);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildYouTubePanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        JPanel search = new JPanel(new BorderLayout(8, 0));
        search.setOpaque(false);
        search.add(youtubeField, BorderLayout.CENTER);
        search.add(youtubeSearchButton, BorderLayout.EAST);
        panel.add(search, BorderLayout.NORTH);

        JPanel results = new JPanel(new BorderLayout(0, 10));
        results.setOpaque(false);
        results.add(Ui.scroll(youtubeResults), BorderLayout.CENTER);
        results.add(youtubeStatus, BorderLayout.SOUTH);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, youtubeStage, results);
        split.setResizeWeight(0.42);
        split.setDividerSize(8);
        split.setBorder(null);
        split.setOpaque(false);
        panel.add(split, BorderLayout.CENTER);

        JPanel actions = Ui.toolbar(youtubePlayButton, youtubeStopButton, youtubeOpenButton, youtubeCopyButton);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel sliderPanel(String label, JSlider slider) {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        panel.setOpaque(false);
        panel.add(Ui.muted(label), BorderLayout.WEST);
        panel.add(slider, BorderLayout.CENTER);
        return panel;
    }

    private void configureControls() {
        folderField.setPreferredSize(new Dimension(360, folderField.getPreferredSize().height));
        playlist.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        playlist.setFixedCellWidth(0);
        playlist.setCellRenderer(new TrackRenderer());
        playlist.setFixedCellHeight(54);
        playlist.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    playSelected();
                }
            }
        });

        youtubeResults.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        youtubeResults.setFixedCellWidth(0);
        youtubeResults.setCellRenderer(new VideoRenderer());
        youtubeResults.setFixedCellHeight(58);
        youtubeResults.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    playSelectedYouTubeVideo();
                }
            }
        });
        youtubeResults.addListSelectionListener(e -> updateYouTubeActions());
        youtubeField.addActionListener(e -> searchYouTube());
        youtubeSearchButton.addActionListener(e -> searchYouTube());
        youtubePlayButton.addActionListener(e -> playSelectedYouTubeVideo());
        youtubeStopButton.addActionListener(e -> stopYouTubeVideo());
        youtubeOpenButton.addActionListener(e -> openSelectedYouTubeVideo());
        youtubeCopyButton.addActionListener(e -> copySelectedYouTubeLink());
        YouTubeAudioPlayer.setListener(() -> SwingUtilities.invokeLater(() -> {
            updateYouTubeStatus();
            updateYouTubeActions();
        }));
        YouTubeAudioPlayer.setFrameListener(image -> SwingUtilities.invokeLater(() -> {
            if (image == null) {
                youtubeStage.clear();
            } else {
                youtubeStage.setFrame(image);
            }
        }));
        updateYouTubeActions();

        progress.setPaintLabels(false);
        progress.setPaintTicks(false);
        volume.setPaintLabels(false);
        volume.setPaintTicks(false);

        browseButton.addActionListener(e -> browseFolder());
        rescanButton.addActionListener(e -> {
            scannedFolder = null;
            refresh();
            frame.showNotification("Music library rescanned", false);
        });
        openButton.addActionListener(e -> openSelectedExternally());
        previousButton.addActionListener(e -> context.getMusicService().previous());
        playButton.addActionListener(e -> playOrToggle());
        stopButton.addActionListener(e -> {
            YouTubeAudioPlayer.stop();
            context.getMusicService().stop();
        });
        nextButton.addActionListener(e -> context.getMusicService().next());

        progress.addChangeListener((ChangeListener) e -> {
            if (!updating && !progress.getValueIsAdjusting()) {
                context.getMusicService().seekPercent(progress.getValue());
            }
        });
        volume.addChangeListener((ChangeListener) e -> {
            if (!updating && !volume.getValueIsAdjusting()) {
                context.getMusicService().setVolume(volume.getValue());
                YouTubeAudioPlayer.setVolume(volume.getValue());
            }
        });
        repeat.addActionListener(e -> {
            if (!updating) {
                context.getMusicService().setRepeat(MusicService.Repeat.valueOf(String.valueOf(repeat.getSelectedItem())));
            }
        });
        shuffle.addActionListener(e -> {
            if (!updating) {
                context.getMusicService().setShuffle(shuffle.isSelected());
            }
        });

        ambientStart.addActionListener(e -> {
            Ambient selected = Ambient.fromName(String.valueOf(ambientCombo.getSelectedItem()));
            try {
                YouTubeAudioPlayer.stop();
                context.getMusicService().startAmbient(selected);
                frame.showNotification("Focus sound started", false);
            } catch (IOException ex) {
                frame.showNotification(message(ex, "Unable to start focus sound."), true);
            }
        });
        ambientStop.addActionListener(e -> {
            context.getMusicService().stopAmbient();
            frame.showNotification("Focus sound stopped", false);
        });
        focusSoundButton.addActionListener(e -> {
            String selected = String.valueOf(ambientCombo.getSelectedItem());
            context.getSettingsService().set("music.focusSound", selected);
            frame.showNotification("Focus sound saved: " + selected, false);
        });
        sleepCombo.addActionListener(e -> restartSleepTimer());
    }

    private void browseFolder() {
        JFileChooser chooser = new JFileChooser(AppConfig.getMusicDir().toFile());
        chooser.setDialogTitle("Choose music folder");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        context.getSettingsService().set("music.folder", chooser.getSelectedFile().getAbsolutePath());
        scannedFolder = null;
        refresh();
        frame.showNotification("Music folder updated", false);
    }

    private void loadPlaylist(Path folder) {
        Track selected = playlist.getSelectedValue();
        List<Track> tracks = context.getMusicService().scan(folder, true);
        playlistModel.clear();
        for (Track track : tracks) {
            playlistModel.addElement(track);
        }
        String lastPath = context.getSettingsService().get("music.lastTrack", "");
        Track restore = null;
        if (selected != null) {
            restore = findByPath(selected.path());
        }
        if (restore == null && !lastPath.isEmpty()) {
            restore = findByPath(java.nio.file.Paths.get(lastPath));
        }
        if (restore != null) {
            playlist.setSelectedValue(restore, true);
        }
    }

    private Track findByPath(Path path) {
        for (int i = 0; i < playlistModel.size(); i++) {
            if (playlistModel.get(i).path().equals(path)) {
                return playlistModel.get(i);
            }
        }
        return null;
    }

    private void playOrToggle() {
        Track selected = playlist.getSelectedValue();
        YouTubeAudioPlayer.stop();
        try {
            if (context.getMusicService().state() == MusicService.State.PLAYING
                    || context.getMusicService().state() == MusicService.State.PAUSED) {
                context.getMusicService().toggle();
                return;
            }
            if (selected == null) {
                frame.showNotification("Choose a track first", true);
                return;
            }
            context.getMusicService().setQueue(playlistTracks());
            context.getSettingsService().set("music.lastTrack", selected.path().toString());
            context.getMusicService().play(selected);
        } catch (IOException e) {
            frame.showNotification(message(e, "Unable to play this track."), true);
        }
    }

    private void playSelected() {
        Track selected = playlist.getSelectedValue();
        if (selected == null) {
            return;
        }
        try {
            context.getMusicService().setQueue(playlistTracks());
            context.getSettingsService().set("music.lastTrack", selected.path().toString());
            context.getMusicService().play(selected);
        } catch (IOException e) {
            frame.showNotification(message(e, "Unable to play this track."), true);
        }
    }

    private List<Track> playlistTracks() {
        List<Track> tracks = new java.util.ArrayList<Track>();
        for (int i = 0; i < playlistModel.size(); i++) {
            tracks.add(playlistModel.get(i));
        }
        return tracks;
    }

    private void openSelectedExternally() {
        Track selected = playlist.getSelectedValue();
        if (selected == null) {
            frame.showNotification("Choose a track first", true);
            return;
        }
        try {
            java.awt.Desktop.getDesktop().open(selected.path().toFile());
            frame.showNotification("Opened in system player", false);
        } catch (Exception e) {
            frame.showNotification(message(e, "Unable to open this file."), true);
        }
    }

    private void searchYouTube() {
        String query = youtubeField.getText();
        if (query == null || query.trim().isEmpty()) {
            frame.showNotification(Messages.tr("Enter a YouTube search term."), true);
            return;
        }
        if (youtubeWorker != null && youtubeWorker.getState() != SwingWorker.StateValue.DONE) {
            youtubeWorker.cancel(true);
        }
        setYouTubeLoading(true);
        youtubeStatus.setText(Messages.tr("Searching YouTube..."));
        final int searchId = ++youtubeSearchId;
        SwingWorker<List<Video>, Void> worker = new SwingWorker<List<Video>, Void>() {
            @Override
            protected List<Video> doInBackground() throws Exception {
                return YouTubeSearchService.search(query);
            }

            @Override
            protected void done() {
                if (searchId != youtubeSearchId) {
                    return;
                }
                setYouTubeLoading(false);
                try {
                    List<Video> videos = get();
                    youtubeModel.clear();
                    for (Video video : videos) {
                        youtubeModel.addElement(video);
                    }
                    youtubeResultSummary = videos.isEmpty()
                            ? Messages.tr("No results. Try another keyword.")
                            : Messages.tr("YouTube results:") + " " + videos.size();
                    youtubeStatus.setText(youtubeResultSummary);
                } catch (CancellationException e) {
                    return;
                } catch (Exception e) {
                    youtubeModel.clear();
                    youtubeResultSummary = message(e, Messages.tr("Unable to search YouTube."));
                    youtubeStatus.setText(youtubeResultSummary);
                    frame.showNotification(youtubeResultSummary, true);
                } finally {
                    updateYouTubeActions();
                }
            }
        };
        youtubeWorker = worker;
        worker.execute();
    }

    private void setYouTubeLoading(boolean loading) {
        youtubeField.setEnabled(!loading);
        youtubeSearchButton.setEnabled(!loading);
    }

    private void updateYouTubeActions() {
        boolean selected = youtubeResults.getSelectedValue() != null;
        youtubePlayButton.setEnabled(selected);
        youtubeStopButton.setEnabled(YouTubeAudioPlayer.isPlaying());
        youtubeOpenButton.setEnabled(selected);
        youtubeCopyButton.setEnabled(selected);
    }

    private void updateYouTubeStatus() {
        if (YouTubeAudioPlayer.isPlaying()) {
            youtubeStatus.setText(Messages.tr("Playing in app:") + " " + YouTubeAudioPlayer.currentTitle());
            youtubeStage.setNowPlaying(YouTubeAudioPlayer.currentTitle(),
                    YouTubeAudioPlayer.currentChannel(), true);
        } else {
            youtubeStage.setNowPlaying("", "", false);
            if (!YouTubeAudioPlayer.lastError().isEmpty()) {
                youtubeStatus.setText(YouTubeAudioPlayer.lastError());
            } else {
                youtubeStatus.setText(youtubeResultSummary);
            }
        }
    }

    private void playSelectedYouTubeVideo() {
        Video video = youtubeResults.getSelectedValue();
        if (video == null) {
            frame.showNotification(Messages.tr("Choose a YouTube result first"), true);
            return;
        }
        if (youtubePlayWorker != null && youtubePlayWorker.getState() != SwingWorker.StateValue.DONE) {
            youtubePlayWorker.cancel(true);
        }
        youtubePlayId++;
        final int playId = youtubePlayId;
        YouTubeAudioPlayer.stop();
        context.getMusicService().stop();
        context.getMusicService().stopAmbient();
        youtubePlayButton.setEnabled(false);
        youtubeStopButton.setEnabled(true);
        youtubeStatus.setText(Messages.tr("Preparing YouTube playback..."));
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                YouTubeAudioPlayer.setVolume(volume.getValue());
                YouTubeAudioPlayer.play(video);
                return null;
            }

            @Override
            protected void done() {
                if (playId != youtubePlayId) {
                    return;
                }
                youtubePlayWorker = null;
                try {
                    get();
                    updateYouTubeStatus();
                    frame.showNotification(Messages.tr("Playing in app"), false);
                } catch (CancellationException e) {
                    return;
                } catch (Exception e) {
                    updateYouTubeStatus();
                    frame.showNotification(message(e, Messages.tr("Unable to play YouTube audio.")), true);
                } finally {
                    updateYouTubeActions();
                }
            }
        };
        youtubePlayWorker = worker;
        worker.execute();
    }

    private void stopYouTubeVideo() {
        if (youtubePlayWorker != null && youtubePlayWorker.getState() != SwingWorker.StateValue.DONE) {
            youtubePlayWorker.cancel(true);
        }
        youtubePlayId++;
        youtubePlayWorker = null;
        YouTubeAudioPlayer.stop();
        updateYouTubeStatus();
        updateYouTubeActions();
        frame.showNotification(Messages.tr("YouTube playback stopped"), false);
    }

    private void openSelectedYouTubeVideo() {
        Video video = youtubeResults.getSelectedValue();
        if (video == null) {
            frame.showNotification(Messages.tr("Choose a YouTube result first"), true);
            return;
        }
        try {
            FileUtils.openWeb(URI.create(video.url()));
            frame.showNotification(Messages.tr("Opened in browser"), false);
        } catch (Exception e) {
            frame.showNotification(message(e, Messages.tr("Unable to open this link.")), true);
        }
    }

    private void copySelectedYouTubeLink() {
        Video video = youtubeResults.getSelectedValue();
        if (video == null) {
            frame.showNotification(Messages.tr("Choose a YouTube result first"), true);
            return;
        }
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(video.url()), null);
            frame.showNotification(Messages.tr("Link copied to clipboard"), false);
        } catch (Exception e) {
            frame.showNotification(message(e, Messages.tr("Unable to copy the link.")), true);
        }
    }

    private void restartSleepTimer() {
        if (sleepTimer != null) {
            sleepTimer.stop();
            sleepTimer = null;
        }
        String selected = String.valueOf(sleepCombo.getSelectedItem());
        if ("Off".equals(selected)) {
            return;
        }
        int minutes = Integer.parseInt(selected.replaceAll("[^0-9]", ""));
        sleepTimer = new Timer(minutes * 60 * 1000, e -> {
            context.getMusicService().stop();
            frame.showNotification("Sleep timer finished", false);
            sleepTimer.stop();
            sleepCombo.setSelectedItem("Off");
        });
        sleepTimer.setRepeats(false);
        sleepTimer.start();
        frame.showNotification("Sleep timer: " + selected, false);
    }

    private void updatePlayer() {
        if (updating) {
            return;
        }
        updating = true;
        try {
            MusicService music = context.getMusicService();
            Track track = music.current();
            nowPlaying.setText(track == null ? "No track selected" : track.name());
            status.setText(music.status());
            playButton.setText(music.state() == MusicService.State.PLAYING ? "Pause" : "Play");
            if (!progress.getValueIsAdjusting()) {
                progress.setValue(music.progressPercent());
            }
            elapsed.setText(MusicService.formatTime(music.elapsedSeconds()));
            int seconds = music.durationSeconds();
            total.setText(seconds > 0 ? MusicService.formatTime(seconds) : "--:--");
            if (!volume.getValueIsAdjusting()) {
                volume.setValue(music.volume());
            }
            selectComboItem(repeat, music.repeat().name());
            shuffle.setSelected(music.shuffle());
        } finally {
            updating = false;
        }
    }

    private static RoundPanel mediaRow(boolean selected, int index, Icon icon) {
        RoundPanel row = new RoundPanel(new BorderLayout(12, 0));
        row.setArc(12);
        row.setBackground(selected ? ThemeManager.accentBackground() : ThemeManager.cardBackground());
        row.setBorderColor(selected ? ThemeManager.accent() : ThemeManager.strongBorder());
        row.setBorder(new EmptyBorder(8, 10, 8, 10));

        RoundPanel marker = new RoundPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        marker.setArc(10);
        marker.setBackground(selected ? ThemeManager.accent() : ThemeManager.listBackground());
        marker.setPreferredSize(new Dimension(30, 30));
        marker.setMaximumSize(new Dimension(30, 30));
        JLabel markerLabel = new JLabel(icon);
        markerLabel.setForeground(selected ? ThemeManager.textOn(ThemeManager.accent()) : ThemeManager.accent());
        marker.add(markerLabel);
        row.add(marker, BorderLayout.WEST);
        return row;
    }

    private static String shorten(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    private static final class TrackRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            RoundPanel row = mediaRow(isSelected, index + 1, Icons.get("music", 16));
            Track track = value instanceof Track ? (Track) value : null;
            String name = track == null ? "" : shorten(track.name(), 52);
            String duration = track != null && track.durationSeconds() > 0
                    ? MusicService.formatTime(track.durationSeconds()) : "--:--";
            String type = "in-app";

            JPanel info = new JPanel(new BorderLayout(0, 2));
            info.setOpaque(false);
            JLabel title = new JLabel(name);
            title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
            title.setForeground(ThemeManager.text());
            JLabel meta = Ui.muted(type + "  ·  " + shorten(track == null ? "" : track.path().getFileName()
                    .toString(), 40));
            meta.setFont(meta.getFont().deriveFont(11f));
            info.add(title, BorderLayout.NORTH);
            info.add(meta, BorderLayout.SOUTH);
            row.add(info, BorderLayout.CENTER);
            row.add(new Badge(duration, ThemeManager.neutralBackground(), ThemeManager.neutralForeground()),
                    BorderLayout.EAST);
            return row;
        }
    }

    private static final class VideoRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            RoundPanel row = mediaRow(isSelected, index + 1, Icons.get("chevron-right", 16));
            Video video = value instanceof Video ? (Video) value : null;
            JPanel info = new JPanel(new BorderLayout(0, 2));
            info.setOpaque(false);
            JLabel title = new JLabel(video == null ? "" : shorten(video.title(), 54));
            title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
            title.setForeground(ThemeManager.text());
            JLabel meta = Ui.muted(video == null ? "" : shorten(video.channel(), 42));
            meta.setFont(meta.getFont().deriveFont(11f));
            info.add(title, BorderLayout.NORTH);
            info.add(meta, BorderLayout.SOUTH);
            row.add(info, BorderLayout.CENTER);
            String duration = video == null || video.duration().isEmpty() ? "--:--" : video.duration();
            row.add(new Badge(duration, ThemeManager.infoBackground(), ThemeManager.infoForeground()),
                    BorderLayout.EAST);
            return row;
        }
    }

    private static JTextField readOnlyField() {
        JTextField field = new JTextField();
        field.setEditable(false);
        return field;
    }

    private static void selectComboItem(JComboBox<String> combo, String value) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (String.valueOf(combo.getItemAt(i)).equalsIgnoreCase(value)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private static String message(Exception e, String fallback) {
        return e.getMessage() == null || e.getMessage().trim().isEmpty() ? fallback : e.getMessage();
    }
}
