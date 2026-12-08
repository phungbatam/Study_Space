$files = @(
  "D:\Tamination\src\main\java\com\studyworkspace\model\Task.java",
  "D:\Tamination\src\main\java\com\studyworkspace\model\Goal.java",
  "D:\Tamination\src\main\java\com\studyworkspace\model\PomodoroSession.java",
  "D:\Tamination\src\main\java\com\studyworkspace\model\StudySession.java",
  "D:\Tamination\src\main\java\com\studyworkspace\model\SubjectStats.java",
  "D:\Tamination\src\main\java\com\studyworkspace\repository\SubjectRepository.java",
  "D:\Tamination\src\main\java\com\studyworkspace\repository\SubjectTopicRepository.java",
  "D:\Tamination\src\main\java\com\studyworkspace\repository\TaskRepository.java",
  "D:\Tamination\src\main\java\com\studyworkspace\repository\GoalRepository.java",
  "D:\Tamination\src\main\java\com\studyworkspace\repository\PomodoroSessionRepository.java",
  "D:\Tamination\src\main\java\com\studyworkspace\repository\StudySessionRepository.java",
  "D:\Tamination\src\main\java\com\studyworkspace\service\SubjectService.java",
  "D:\Tamination\src\main\java\com\studyworkspace\service\StatisticsService.java",
  "D:\Tamination\src\main\java\com\studyworkspace\view\dialogs\SubjectDialog.java",
  "D:\Tamination\src\main\java\com\studyworkspace\view\dialogs\TaskDialog.java",
  "D:\Tamination\src\main\java\com\studyworkspace\view\dialogs\GoalDialog.java",
  "D:\Tamination\src\main\java\com\studyworkspace\view\pages\SubjectsPanel.java",
  "D:\Tamination\src\main\java\com\studyworkspace\view\pages\StudyManagerPanel.java",
  "D:\Tamination\src\main\java\com\studyworkspace\controller\ActionController.java",
  "D:\Tamination\src\main\java\com\studyworkspace\app\AppContext.java"
)
foreach($f in $files){ if(!(Test-Path -LiteralPath $f)){ Write-Output "MISSING:$f" } }
