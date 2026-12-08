package com.studyworkspace.app;

import com.studyworkspace.command.CommandRegistry;
import com.studyworkspace.command.KeybindingManager;
import com.studyworkspace.config.AppConfig;
import com.studyworkspace.config.AppConfigBridge;
import com.studyworkspace.config.ConfigurationManager;
import com.studyworkspace.config.SettingsServiceBridge;
import com.studyworkspace.config.plugin.PluginManager;
import com.studyworkspace.database.DatabaseManager;
import com.studyworkspace.repository.ActivityRepository;
import com.studyworkspace.repository.DocumentRepository;
import com.studyworkspace.repository.HabitRepository;
import com.studyworkspace.repository.NoteRepository;
import com.studyworkspace.repository.FolderRepository;
import com.studyworkspace.repository.GoalRepository;
import com.studyworkspace.repository.NotificationJobRepository;
import com.studyworkspace.repository.PomodoroSessionRepository;
import com.studyworkspace.repository.ReminderRepository;
import com.studyworkspace.repository.ScheduleRepository;
import com.studyworkspace.repository.SettingsRepository;
import com.studyworkspace.repository.StudySessionRepository;
import com.studyworkspace.repository.SessionReflectionRepository;
import com.studyworkspace.repository.SubjectRepository;
import com.studyworkspace.repository.SubjectTopicRepository;
import com.studyworkspace.repository.TagRepository;
import com.studyworkspace.repository.TaskRepository;
import com.studyworkspace.repository.TimetablePeriodRepository;
import com.studyworkspace.repository.TimetableRepository;
import com.studyworkspace.service.AdvancedStatsService;
import com.studyworkspace.service.StudyAnalyticsService;
import com.studyworkspace.service.SessionReflectionService;
import com.studyworkspace.service.DailyPlanService;
import com.studyworkspace.service.DashboardLayoutService;
import com.studyworkspace.service.DocumentService;
import com.studyworkspace.service.ExportService;
import com.studyworkspace.service.FolderService;
import com.studyworkspace.service.GoalService;
import com.studyworkspace.service.MusicService;
import com.studyworkspace.service.NoteService;
import com.studyworkspace.service.HabitService;
import com.studyworkspace.service.NotificationScheduler;
import com.studyworkspace.service.NotificationService;
import com.studyworkspace.service.PomodoroService;
import com.studyworkspace.service.ReminderService;
import com.studyworkspace.service.ScheduleService;
import com.studyworkspace.service.SecurityService;
import com.studyworkspace.service.SettingsService;
import com.studyworkspace.service.StatisticsService;
import com.studyworkspace.service.SubjectService;
import com.studyworkspace.service.TagService;
import com.studyworkspace.service.TaskService;
import com.studyworkspace.service.TimetableService;
import com.studyworkspace.service.update.UpdateManager;

public final class AppContext {
    private final AppEventBus eventBus = new AppEventBus();
    private final SubjectService subjectService;
    private final TimetableService timetableService;
    private final ScheduleService scheduleService;
    private final TaskService taskService;
    private final DailyPlanService dailyPlanService;
    private final NotificationService notificationService;
    private final NotificationScheduler notificationScheduler;
    private final GoalService goalService;
    private final FolderService folderService;
    private final DocumentService documentService;
    private final StatisticsService statisticsService;
    private final DashboardLayoutService dashboardLayoutService;
    private final SettingsService settingsService;
    private final SecurityService securityService;
    private final TagService tagService;
    private final PomodoroService pomodoroService;
    private final ReminderService reminderService;
    private final AdvancedStatsService advancedStatsService;
    private final StudyAnalyticsService studyAnalyticsService;
    private final StudySessionRepository sessionRepository;
    private final SessionReflectionService sessionReflectionService;
    private final NoteService noteService;
    private final HabitService habitService;
    private final ExportService exportService;
    private final MusicService musicService;
    private final UpdateManager updateManager;
    private final ConfigurationManager configurationManager;
    private final CommandRegistry commandRegistry;
    private final KeybindingManager keybindingManager;
    private final PluginManager pluginManager;

    public AppContext() {
        AppConfig.load();
        DatabaseManager.initialize(AppConfig.getDatabasePath());

        SubjectRepository subjectRepository = new SubjectRepository();
        SubjectTopicRepository subjectTopicRepository = new SubjectTopicRepository();
        ScheduleRepository scheduleRepository = new ScheduleRepository();
        TaskRepository taskRepository = new TaskRepository();
        GoalRepository goalRepository = new GoalRepository();
        FolderRepository folderRepository = new FolderRepository();
        DocumentRepository documentRepository = new DocumentRepository();
        StudySessionRepository sessionRepository = new StudySessionRepository();
        SessionReflectionRepository sessionReflectionRepository = new SessionReflectionRepository();
        SettingsRepository settingsRepository = new SettingsRepository();
        ActivityRepository activityRepository = new ActivityRepository();
        TagRepository tagRepository = new TagRepository();
        PomodoroSessionRepository pomodoroRepository = new PomodoroSessionRepository();
        ReminderRepository reminderRepository = new ReminderRepository();
        TimetableRepository timetableRepository = new TimetableRepository();
        TimetablePeriodRepository timetablePeriodRepository = new TimetablePeriodRepository();
        NotificationJobRepository notificationJobRepository = new NotificationJobRepository();
        NoteRepository noteRepository = new NoteRepository();
        HabitRepository habitRepository = new HabitRepository();

        tagService = new TagService(tagRepository, activityRepository, eventBus);
        subjectService = new SubjectService(subjectRepository, subjectTopicRepository,
                activityRepository, eventBus);
        settingsService = new SettingsService(settingsRepository, eventBus);
        dashboardLayoutService = new DashboardLayoutService(settingsService);
        notificationService = new NotificationService(notificationJobRepository, taskRepository, scheduleRepository,
                settingsService, activityRepository, eventBus);
        notificationScheduler = new NotificationScheduler(notificationService);
        timetableService = new TimetableService(timetableRepository, timetablePeriodRepository,
                activityRepository, eventBus);
        scheduleService = new ScheduleService(scheduleRepository, sessionRepository, activityRepository, eventBus,
                notificationService);
        reminderService = new ReminderService(reminderRepository, activityRepository, eventBus);
        taskService = new TaskService(taskRepository, activityRepository, eventBus, tagService, reminderService,
                notificationService);
        dailyPlanService = new DailyPlanService(scheduleService, taskService, activityRepository, eventBus);
        goalService = new GoalService(goalRepository, activityRepository, eventBus, taskService);
        folderService = new FolderService(folderRepository, activityRepository, eventBus);
        documentService = new DocumentService(documentRepository, folderRepository, activityRepository, eventBus, tagService);
        noteService = new NoteService(noteRepository, activityRepository, eventBus, tagService);
        habitService = new HabitService(habitRepository, activityRepository, eventBus);
        statisticsService = new StatisticsService(dailyPlanService, taskService, scheduleService, goalService,
                sessionRepository, activityRepository, eventBus);
        musicService = new MusicService(settingsService, eventBus);
        updateManager = new UpdateManager(settingsService, eventBus);
        securityService = new SecurityService(settingsService);
        pomodoroService = new PomodoroService(pomodoroRepository, sessionRepository, activityRepository, eventBus);
        advancedStatsService = new AdvancedStatsService(sessionRepository, pomodoroRepository, taskRepository,
                subjectRepository, tagRepository);
        this.sessionRepository = sessionRepository;
        studyAnalyticsService = new StudyAnalyticsService(sessionRepository);
        sessionReflectionService = new SessionReflectionService(sessionReflectionRepository, sessionRepository, activityRepository, eventBus);
        exportService = new ExportService(new ExportService.AppContextExports() {
            @Override public Iterable<?> subjects() { return subjectService.findAll(); }
            @Override public Iterable<?> schedules() { return scheduleService.findAll(); }
            @Override public Iterable<?> tasks() { return taskService.findAll(); }
            @Override public Iterable<?> goals() { return goalService.findAll(); }
            @Override public Iterable<?> folders() { return folderService.findAll(); }
            @Override public Iterable<?> documents() { return documentService.findAll(); }
            @Override public Iterable<?> tags() { return tagService.findAll(); }
            @Override public Iterable<?> reminders() { return reminderService.all(500); }
            @Override public Iterable<?> focusSessions() { return pomodoroService.recent(500); }
            @Override public Iterable<?> notes() { return noteService.findAll(null, null); }
            @Override public Iterable<?> habits() { return habitService.findAll(true); }
        });
        settingsService.syncToConfig();

        configurationManager = new ConfigurationManager(AppConfig.getConfigDir());
        configurationManager.addLegacyBridge(new AppConfigBridge());
        configurationManager.addLegacyBridge(new SettingsServiceBridge(settingsService));
        configurationManager.load();
        commandRegistry = new CommandRegistry();
        keybindingManager = new KeybindingManager(configurationManager, commandRegistry);
        pluginManager = new PluginManager(configurationManager.pluginsDir(), commandRegistry);
    }

    public AppEventBus getEventBus() { return eventBus; }

    public ConfigurationManager getConfigurationManager() { return configurationManager; }

    public CommandRegistry getCommandRegistry() { return commandRegistry; }

    public KeybindingManager getKeybindingManager() { return keybindingManager; }

    public PluginManager getPluginManager() { return pluginManager; }

    public void close() {
        notificationScheduler.stop();
        pluginManager.close();
        configurationManager.close();
    }
    public UpdateManager getUpdateManager() { return updateManager; }
    public SubjectService getSubjectService() { return subjectService; }
    public TimetableService getTimetableService() { return timetableService; }
    public ScheduleService getScheduleService() { return scheduleService; }
    public TaskService getTaskService() { return taskService; }
    public DailyPlanService getDailyPlanService() { return dailyPlanService; }
    public NotificationService getNotificationService() { return notificationService; }
    public NotificationScheduler getNotificationScheduler() { return notificationScheduler; }
    public GoalService getGoalService() { return goalService; }
    public FolderService getFolderService() { return folderService; }
    public DocumentService getDocumentService() { return documentService; }
    public StatisticsService getStatisticsService() { return statisticsService; }
    public DashboardLayoutService getDashboardLayoutService() { return dashboardLayoutService; }
    public SettingsService getSettingsService() { return settingsService; }
    public SecurityService getSecurityService() { return securityService; }
    public TagService getTagService() { return tagService; }
    public PomodoroService getPomodoroService() { return pomodoroService; }
    public ReminderService getReminderService() { return reminderService; }
    public AdvancedStatsService getAdvancedStatsService() { return advancedStatsService; }
    public StudyAnalyticsService getStudyAnalyticsService() { return studyAnalyticsService; }
    public StudySessionRepository getStudySessionRepository() { return sessionRepository; }
    public SessionReflectionService getSessionReflectionService() { return sessionReflectionService; }
    public ExportService getExportService() { return exportService; }
    public MusicService getMusicService() { return musicService; }
    public NoteService getNoteService() { return noteService; }
    public HabitService getHabitService() { return habitService; }
}

