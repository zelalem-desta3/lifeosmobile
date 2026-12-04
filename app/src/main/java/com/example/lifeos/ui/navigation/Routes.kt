package com.example.lifeos.ui.navigation

import kotlinx.serialization.Serializable

sealed interface Route {
    // Bottom / Rail primary tabs
    @Serializable data object Today : Route
    @Serializable data object Goals : Route
    @Serializable data object Planner : Route
    @Serializable data object Coach : Route
    @Serializable data object More : Route

    // Goal routes
    @Serializable data object NewGoal : Route
    @Serializable data class GoalDetail(val id: String) : Route
    @Serializable data class EditGoal(val id: String) : Route

    // Feature & Secondary screens
    @Serializable data object CommandCenter : Route
    @Serializable data class FeatureModule(val featureId: String) : Route
    @Serializable data object FocusTimer : Route
    @Serializable data object FutureSimulator : Route
    @Serializable data object Vault : Route
    @Serializable data object Habits : Route
    @Serializable data object Insights : Route
    @Serializable data object Settings : Route
    @Serializable data object NotificationCenter : Route
    @Serializable data object SecondBrainSearch : Route

    // Knowledge, Wisdom, Questionnaires, Workspaces
    @Serializable data object QuestionnairesList : Route
    @Serializable data class QuestionnaireWizard(val familyId: String, val goalId: String? = null) : Route
    @Serializable data object LibraryList : Route
    @Serializable data class BookReader(val id: String) : Route
    @Serializable data object Wisdom : Route
    @Serializable data object WorkspacesList : Route
    @Serializable data class WorkspaceDetail(val slug: String) : Route

    // LIFEOS 9.0 Autonomous Personal Intelligence
    @Serializable data object VoiceAssistant : Route
    @Serializable data object AgentOrchestrator : Route
    @Serializable data object Predictions : Route
    @Serializable data object KnowledgeGraph : Route
    @Serializable data object AutomationStudio : Route
    @Serializable data object DigitalTwin : Route
    @Serializable data object CareerLearning : Route
    @Serializable data object DeviceIntegrations : Route
    @Serializable data object IntegrationsCenter : Route
    @Serializable data object Achievements : Route
    @Serializable data object SystemHealth : Route

    // LIFEOS X Experience & Engagement Screens
    @Serializable data object PersonalUniverse : Route
    @Serializable data object AiMissionControl : Route
    @Serializable data object SkillTree : Route
    @Serializable data object DiscoveryEngine : Route
    @Serializable data object LifeTimeline : Route
    @Serializable data object ResearchRadar : Route

    // LIFEOS 2.0 Universal Routes
    @Serializable data object DevOpsCenter : Route
    @Serializable data object DocumentStudio : Route
    @Serializable data object OpportunityHub : Route
    @Serializable data object ExperimentsLab : Route
    @Serializable data object MeetingIntelligence : Route

    // Optional Self-Hosted Server Cloud Screens
    @Serializable data object Account : Route
    @Serializable data object Decisions : Route
    @Serializable data object CloudGoals : Route
    @Serializable data object CloudCoach : Route
    @Serializable data object ServerPlanner : Route
    @Serializable data object Analytics : Route
    @Serializable data object Calendar : Route
    @Serializable data object ServerQuestionnaires : Route
}
