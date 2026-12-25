export type MemberRole = 'father' | 'mother' | 'child' | 'grandmother' | 'other';
export type Mood = 'relaxed' | 'tired' | 'anxious' | 'happy' | 'angry' | 'sad';
export type Sensitivity = 'normal' | 'private' | 'sensitive';
export type SuggestionStatus = 'pending' | 'done' | 'skipped';
export type CandidateStatus = 'pending' | 'confirmed' | 'rejected';
export type TaskStatus = 'pending' | 'done' | 'skipped' | 'archived';
export type FamilyListType = 'shopping' | 'packing' | 'medical' | 'activity' | 'other';
export type FamilyListStatus = 'active' | 'completed' | 'archived';
export type FamilyListSourceType = 'manual' | 'ai_inbox';
export type FamilyTripStatus = 'active' | 'completed' | 'archived';
export type TaskHelpfulness = 'helpful' | 'partly_helpful' | 'not_helpful';
export type TaskChildResponse = 'positive' | 'mixed' | 'no_change' | 'worse' | 'not_observed';
export type TaskParentJudgment = 'sustainable' | 'needs_adjustment' | 'not_sustainable' | 'not_sure';
export type TaskAdjustmentReason =
  | 'child_response'
  | 'parent_sustainability'
  | 'timing'
  | 'too_complex'
  | 'new_context'
  | 'not_executed'
  | 'other';
export type TaskSourceType =
  | 'ai_suggestion'
  | 'ai_inbox'
  | 'manual'
  | 'child_rule_review'
  | 'child_weekly_rule_review'
  | 'child_regulation_review';
export type ChildTopicStatus = 'active' | 'archived';
export type ChildTopicCategory = 'rule_building';
export type ChildEntryIntensity = 'low' | 'medium' | 'high';
export type ChildRuleExperimentStatus = 'active' | 'completed' | 'paused' | 'archived';
export type ChildRuleDecision = 'continue' | 'adjust' | 'pause' | 'stabilize';
export type ChildRulePlaybookStatus = 'active' | 'superseded' | 'archived';
export type ChildRegulationIntensity = 'low' | 'medium' | 'high';
export type MemorySourceType =
  | 'ai_summary'
  | 'child_rule_review'
  | 'child_rule_playbook'
  | 'child_weekly_rule_review';

export interface Family {
  id: number;
  name: string;
  timezone: string;
  createdAt: string;
  updatedAt: string;
}

export interface FamilyUpdateRequest {
  name?: string;
  timezone?: string;
}

export interface FamilyMember {
  id: number;
  familyId: number;
  displayName: string;
  role: MemberRole;
  birthDate: string | null;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface DailyJournal {
  id: number;
  familyId: number;
  authorMemberId: number | null;
  journalDate: string;
  content: string;
  involvedMemberIds?: number[];
  tags?: string[];
  mood: Mood | null;
  hasConflict: boolean;
  memorableMoment: string | null;
  tomorrowAttention: string | null;
  sensitivityLevel: Sensitivity;
  aiAllowed: boolean;
  memoryCandidateAllowed: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface JournalDayStatus {
  date: string;
  journalCount: number;
  recorded: boolean;
}

export interface JournalRequest {
  journalDate: string;
  authorMemberId: number | null;
  content: string;
  involvedMemberIds: number[];
  tags: string[];
  mood: Mood | null;
  hasConflict: boolean;
  memorableMoment: string | null;
  tomorrowAttention: string | null;
  sensitivityLevel: Sensitivity;
  aiAllowed: boolean;
  memoryCandidateAllowed: boolean;
}

export interface FeedbackRequest {
  status?: SuggestionStatus;
  feedbackScore?: number;
  feedbackNote?: string;
}

export interface MemberRequest {
  displayName: string;
  role: MemberRole;
  birthDate: string | null;
  notes: string | null;
}

export interface AiSuggestion {
  id: number;
  familyId: number;
  sourceSummaryId: number;
  forDate: string;
  title: string;
  reason: string | null;
  steps?: string[];
  suggestedWords: string | null;
  status: SuggestionStatus;
  feedbackScore: number | null;
  feedbackNote: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface FamilyTask {
  id: number;
  familyId: number;
  title: string;
  description: string | null;
  assignedMemberId: number | null;
  dueDate: string | null;
  dueTime: string | null;
  status: TaskStatus;
  sourceType: TaskSourceType;
  sourceId: number | null;
  sensitivityLevel: Sensitivity;
  feedbackScore: number | null;
  feedbackNote: string | null;
  outcomeFeedback: TaskOutcomeFeedback | null;
  createdAt: string;
  updatedAt: string;
}

export interface TaskRequest {
  title: string;
  description: string | null;
  assignedMemberId: number | null;
  dueDate: string | null;
  dueTime: string | null;
  sourceType: TaskSourceType;
  sourceId: number | null;
  sensitivityLevel: Sensitivity;
  sourceDraftKey?: string | null;
  decisionContext?: TaskDecisionContext | null;
}

export interface TaskPatchRequest {
  title?: string;
  description?: string | null;
  assignedMemberId?: number | null;
  dueDate?: string | null;
  dueTime?: string | null;
  sensitivityLevel?: Sensitivity;
}

export interface TaskFeedbackRequest {
  feedbackScore?: number | null;
  feedbackNote?: string | null;
  outcomeFeedback?: TaskOutcomeFeedback | null;
}

export interface TaskOutcomeFeedback {
  helpfulness: TaskHelpfulness | null;
  childResponse: TaskChildResponse | null;
  parentJudgment: TaskParentJudgment | null;
  adjustmentReason: TaskAdjustmentReason | null;
  observation: string | null;
}

export interface TaskDecisionContext {
  confirmationKey: string;
  childMemberId: number;
  query: string;
  decisionMode: 'continue' | 'adjust';
  previousDecisionSessionId: number | null;
  adjustmentReason: TaskAdjustmentReason | null;
  adjustmentObservation: string | null;
}

export interface TaskDraft {
  title: string;
  description: string | null;
  dueDate: string | null;
  dueTime: string | null;
  assignedMemberId: number | null;
  sensitivityLevel: Sensitivity;
  sourceType: TaskSourceType;
  sourceId: number | null;
  confidence: number;
  clarificationQuestion: string | null;
  decisionContext?: TaskDecisionContext | null;
}

export interface TaskDraftRequest {
  input: string;
}

export interface FamilyListItem {
  id: number;
  listId: number;
  position: number;
  content: string;
  quantity: string | null;
  note: string | null;
  checked: boolean;
  checkedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface FamilyList {
  id: number;
  familyId: number;
  title: string;
  listType: FamilyListType;
  targetDate: string | null;
  status: FamilyListStatus;
  sourceType: FamilyListSourceType;
  sourceDraftKey: string | null;
  sensitivityLevel: Sensitivity;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
  items: FamilyListItem[];
}

export interface FamilyListItemRequest {
  content: string;
  quantity: string | null;
  note: string | null;
}

export interface FamilyListRequest {
  title: string;
  listType: FamilyListType;
  targetDate: string | null;
  sourceType: FamilyListSourceType;
  sourceDraftKey: string | null;
  sensitivityLevel: Sensitivity;
  items: FamilyListItemRequest[];
}

// ---- P1.16D 手动清单模板（家庭数据，参与导出与全量删除） ----

export interface FamilyListTemplate {
  id: number;
  familyId: number;
  title: string;
  listType: FamilyListType;
  items: string[];
  createdAt: string;
  updatedAt: string;
}

export interface FamilyListTemplateRequest {
  title: string;
  listType: FamilyListType;
  items: string[];
}

export interface FamilyListPatchRequest {
  title: string;
  listType: FamilyListType;
  targetDate: string | null;
  sensitivityLevel: Sensitivity;
}

export interface FamilyListItemPatchRequest {
  content?: string;
  quantity?: string | null;
  note?: string | null;
  position?: number;
  checked?: boolean;
}

export interface FamilyTripItineraryItem {
  id: number;
  tripId: number;
  itemDate: string;
  startTime: string | null;
  endTime: string | null;
  position: number;
  title: string;
  location: string | null;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface FamilyTrip {
  id: number;
  familyId: number;
  title: string;
  destination: string;
  startDate: string;
  endDate: string;
  status: FamilyTripStatus;
  notes: string | null;
  sensitivityLevel: Sensitivity;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
  memberIds: number[];
  itineraryItems: FamilyTripItineraryItem[];
  preparationLists: FamilyTripPreparationList[];
}

export interface FamilyTripPreparationList {
  listId: number;
  title: string;
  listType: FamilyListType;
  targetDate: string | null;
  status: FamilyListStatus;
  sensitivityLevel: Sensitivity;
  completedItemCount: number;
  totalItemCount: number;
}

export interface FamilyTripRequest {
  title: string;
  destination: string;
  startDate: string;
  endDate: string;
  notes: string | null;
  sensitivityLevel: Sensitivity;
  memberIds: number[];
}

export interface FamilyTripPatchRequest {
  title?: string;
  destination?: string;
  startDate?: string;
  endDate?: string;
  notes?: string | null;
  sensitivityLevel?: Sensitivity;
  memberIds?: number[];
}

export interface FamilyTripItineraryItemRequest {
  itemDate: string;
  startTime: string | null;
  endTime: string | null;
  title: string;
  location: string | null;
  notes: string | null;
}

export interface FamilyTripItineraryItemPatchRequest {
  itemDate?: string;
  startTime?: string | null;
  endTime?: string | null;
  title?: string;
  location?: string | null;
  notes?: string | null;
}

export interface ListDraftItem {
  content: string;
  quantity: string | null;
  note: string | null;
}

export interface ListDraft {
  title: string;
  listType: FamilyListType;
  targetDate: string | null;
  sensitivityLevel: Sensitivity;
  items: ListDraftItem[];
}

interface ActionDraftBase {
  confidence: number;
  summary: string;
}

export interface TaskActionDraft extends ActionDraftBase {
  draftKey: string;
  intent: 'task';
  taskDraft: TaskDraft;
  listDraft: null;
  question: null;
}

export interface ListActionDraft extends ActionDraftBase {
  draftKey: string;
  intent: 'list';
  taskDraft: null;
  listDraft: ListDraft;
  question: null;
}

export interface QuestionActionDraft extends ActionDraftBase {
  draftKey: null;
  intent: 'question';
  taskDraft: null;
  listDraft: null;
  question: string;
}

export type ActionDraft = TaskActionDraft | ListActionDraft | QuestionActionDraft;

export interface ActionDraftRequest {
  input: string;
  preferredType?: 'task' | 'list' | null;
}

export interface TomorrowAction {
  title: string;
  reason: string | null;
  steps?: string[];
  suggestedWords: string | null;
}

export interface DailySummaryMemoryCandidate {
  title: string;
  content: string;
  reason: string | null;
  sensitivity: Sensitivity;
  sourceJournalIds: number[];
}

export interface RiskFlag {
  level: 'low' | 'medium' | 'high';
  message: string;
  boundary: string;
}

export interface DailySummaryOutput {
  summary: string;
  positiveSignals?: string[];
  attentionPoints?: string[];
  tomorrowAction: TomorrowAction;
  memoryCandidates?: DailySummaryMemoryCandidate[];
  riskFlags?: RiskFlag[];
}

export interface AiSummary {
  id: number;
  familyId: number;
  journalDate: string;
  output: DailySummaryOutput;
  modelProvider: string;
  modelName: string;
  promptVersion: string;
  stale: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface AiSummaryMeta {
  id: number;
  modelProvider: string;
  modelName: string;
  promptVersion: string;
  createdAt: string;
  updatedAt: string;
}

export interface SummaryResult {
  summary: AiSummary;
  suggestion: AiSuggestion;
  candidates?: MemoryCandidate[];
}

export interface SummaryRequest {
  journalDate: string;
}

export interface SummaryView {
  journalDate: string;
  summary: DailySummaryOutput | null;
  meta: AiSummaryMeta | null;
  stale: boolean;
  suggestion: AiSuggestion | null;
  sourceTaskStatus?: TaskStatus | null;
  candidates: MemoryCandidate[];
}

export interface AiSettings {
  provider: string;
  modelName: string;
  baseUrl: string;
  promptVersion: string;
  cloudAllowed: boolean;
  fakeResponseEnabled: boolean;
  apiKeyConfigured: boolean;
}

export interface MemoryCandidate {
  id: number;
  familyId: number;
  sourceSummaryId: number | null;
  sourceType: MemorySourceType;
  sourceId: number;
  journalDate: string;
  sourceJournalIds?: number[];
  title: string;
  content: string;
  reason: string | null;
  sensitivityLevel: Sensitivity;
  status: CandidateStatus;
  createdAt: string;
  updatedAt: string;
}

export interface FamilyMemory {
  id: number;
  familyId: number;
  sourceCandidateId: number | null;
  title: string;
  content: string;
  tags?: string[];
  occurredDate: string;
  sensitivityLevel: Sensitivity;
  createdAt: string;
  updatedAt: string;
}

export interface MemoryUpdateRequest {
  title?: string;
  content?: string;
  tags?: string[];
  occurredDate?: string;
  sensitivityLevel?: Sensitivity;
}

export interface ConfirmMemoryCandidateRequest {
  confirmSensitive?: boolean;
}

export interface ApiError {
  code: string;
  message: string;
  retryable: boolean;
}

export interface ChildGrowthTopic {
  id: number;
  familyId: number;
  childMemberId: number;
  title: string;
  category: ChildTopicCategory;
  description: string | null;
  status: ChildTopicStatus;
  createdAt: string;
  updatedAt: string;
}

export interface ChildTopicRequest {
  childMemberId: number | null;
  title: string;
  description: string | null;
}

export interface ChildGrowthEntry {
  id: number;
  familyId: number;
  topicId: number;
  journalId: number;
  entryDate: string;
  ruleName: string;
  scene: string | null;
  childReaction: string | null;
  parentResponse: string | null;
  outcome: string | null;
  nextObservation: string | null;
  intensity: ChildEntryIntensity | null;
  createdAt: string;
  updatedAt: string;
}

export interface ChildGrowthEntryRequest {
  topicId: number;
  entryDate: string;
  content: string;
  ruleName: string;
  scene: string | null;
  childReaction: string | null;
  parentResponse: string | null;
  outcome: string | null;
  nextObservation: string | null;
  intensity: ChildEntryIntensity | null;
  aiAllowed: boolean;
  memoryCandidateAllowed: boolean;
  sensitivityLevel: Sensitivity;
}

export interface ChildRuleExperiment {
  id: number;
  familyId: number;
  topicId: number;
  title: string;
  hypothesis: string;
  strategySteps: string[];
  successSignal: string;
  startDate: string;
  endDate: string | null;
  status: ChildRuleExperimentStatus;
  createdFromReviewId: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface ChildRuleExperimentRequest {
  title: string;
  hypothesis: string;
  strategySteps: string[];
  successSignal: string;
  startDate: string | null;
  endDate: string | null;
  createdFromReviewId: number | null;
}

export interface ChildRulePlaybook {
  id: number;
  familyId: number;
  topicId: number;
  experimentId: number | null;
  title: string;
  goal: string;
  scenario: string | null;
  actionSteps: string[];
  scripts: string[];
  avoidances: string[];
  fallbackSteps: string[];
  successSignal: string;
  evidenceSummary: string | null;
  status: ChildRulePlaybookStatus;
  version: number;
  createdFromReviewId: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface ChildRulePlaybookRequest {
  experimentId: number | null;
  title: string;
  goal: string;
  scenario: string | null;
  actionSteps: string[];
  scripts: string[];
  avoidances: string[];
  fallbackSteps: string[];
  successSignal: string;
  evidenceSummary: string | null;
  createdFromReviewId: number | null;
}

export interface ChildTonightAction {
  title: string;
  trigger: string | null;
  script: string | null;
  fallback: string | null;
}

export interface ChildRulePlaybookDraft {
  draft: ChildRulePlaybookRequest;
  tonightAction: ChildTonightAction;
  confidence: number;
  missingEvidence: string[];
}

export interface ChildRulePlaybookDraftRequest {
  reviewId: number | null;
  experimentId: number | null;
  days: number | null;
}

export interface ChildEntryDraftRequest {
  topicId: number;
  text: string;
  entryDate: string | null;
}

export interface ChildEveningReviewDraftRequest {
  text: string;
  entryDate: string | null;
}

export interface ChildEntryDraft {
  draft: ChildGrowthEntryRequest;
  confidence: number;
  missingFields: string[];
}

export interface ChildRuleReview {
  id: number;
  familyId: number;
  topicId: number;
  reviewDate: string;
  sourceEntryIds: number[];
  summary: string;
  possibleReasons: string[];
  whatWorked: string[];
  whatToAdjust: string[];
  tomorrowActionTitle: string;
  tomorrowActionSteps: string[];
  experimentId: number | null;
  decision: ChildRuleDecision | null;
  decisionReason: string | null;
  playbookId: number | null;
  playbookUpdateSummary: string | null;
  taskId: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface ChildEveningReviewDraft {
  entryDraft: ChildEntryDraft;
  playbookUpdateDraft: ChildRulePlaybookRequest | null;
  decisionSuggestion: ChildRuleDecision | null;
  tonightActionFeedbackPrompt: string | null;
}

export interface ChildWeeklyEvidenceCoverage {
  entryCount: number;
  taskFeedbackCount: number;
  dailyReviewCount: number;
  excludedPrivateEntryCount: number;
  missingEvidence: string[];
}

export interface ChildWeeklyRuleReviewDraftRequest {
  weekStart: string | null;
}

export interface ChildWeeklyRuleReviewDraft {
  weekStart: string;
  weekEnd: string;
  evidenceCoverage: ChildWeeklyEvidenceCoverage;
  summary: string;
  observedPatterns: string[];
  whatWorked: string[];
  stuckPoints: string[];
  possibleReasons: string[];
  decision: ChildRuleDecision;
  decisionReason: string | null;
  nextWeekFocus: string;
  nextActionTitle: string;
  nextActionSteps: string[];
  playbookUpdateDraft: ChildRulePlaybookRequest | null;
  experimentUpdateDraft: ChildRuleExperimentRequest | null;
  confidence: number;
  missingEvidence: string[];
}

export interface ChildWeeklyRuleReviewRequest {
  weekStart: string;
  summary: string;
  observedPatterns: string[];
  whatWorked: string[];
  stuckPoints: string[];
  possibleReasons: string[];
  decision: ChildRuleDecision;
  decisionReason: string | null;
  nextWeekFocus: string;
  nextActionTitle: string;
  nextActionSteps: string[];
  playbookUpdateDraft: ChildRulePlaybookRequest | null;
  experimentUpdateDraft: ChildRuleExperimentRequest | null;
}

export interface ChildWeeklyRuleReview extends ChildWeeklyRuleReviewRequest {
  id: number;
  familyId: number;
  topicId: number;
  playbookId: number | null;
  playbookVersion: number | null;
  experimentId: number | null;
  experimentUpdatedAt: string | null;
  weekEnd: string;
  sourceEntryIds: number[];
  sourceReviewIds: number[];
  sourceTaskIds: number[];
  evidenceCoverage: ChildWeeklyEvidenceCoverage;
  taskId: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface ChildTopicFacts {
  topic: ChildGrowthTopic;
  currentExperiment: ChildRuleExperiment | null;
  recentEntries: ChildGrowthEntry[];
  taskFeedback: FamilyTask[];
  patterns: string[];
  workedResponses: string[];
  stuckPoints: string[];
}

export interface ChildHomeInsight {
  topic: ChildGrowthTopic | null;
  currentExperiment: ChildRuleExperiment | null;
  latestReview: ChildRuleReview | null;
  recentEntryCount: number;
  prompt: string;
  weeklyReviewDue: boolean;
  dueWeekStart: string | null;
  weeklyReviewDueCount: number;
}

export interface ChildRegulationEpisode {
  id: number;
  familyId: number;
  childMemberId: number;
  journalId: number;
  episodeDate: string;
  trigger: string | null;
  observedSignals: string[];
  parentFirstResponse: string | null;
  boundaryUsed: string | null;
  repairAttempt: string | null;
  recoveryOutcome: string | null;
  intensity: ChildRegulationIntensity;
  createdAt: string;
  updatedAt: string;
}

export interface ChildRegulationEpisodeRequest {
  childMemberId: number | null;
  episodeDate: string | null;
  content: string;
  trigger: string | null;
  observedSignals: string[];
  parentFirstResponse: string | null;
  boundaryUsed: string | null;
  repairAttempt: string | null;
  recoveryOutcome: string | null;
  intensity: ChildRegulationIntensity;
  aiAllowed: boolean;
  memoryCandidateAllowed: boolean;
  sensitivityLevel: Sensitivity;
}

export interface ChildRegulationEvidenceCoverage {
  episodeCount: number;
  taskFeedbackCount: number;
  excludedPrivateEpisodeCount: number;
  missingEvidence: string[];
}

export interface ChildRegulationReviewDraftRequest {
  childMemberId: number | null;
  days: number | null;
}

export interface ChildRegulationReviewDraft {
  childMemberId: number;
  windowStart: string;
  windowEnd: string;
  evidenceCoverage: ChildRegulationEvidenceCoverage;
  facts: string[];
  possibleTriggers: string[];
  connectionScript: string;
  boundaryScript: string;
  repairAction: string;
  nextObservation: string;
  supportNote: string | null;
  confidence: number;
  missingEvidence: string[];
}

export interface ChildRegulationReviewRequest {
  childMemberId: number | null;
  windowStart: string;
  facts: string[];
  possibleTriggers: string[];
  connectionScript: string;
  boundaryScript: string;
  repairAction: string;
  nextObservation: string;
  supportNote: string | null;
  confidence: number;
}

export interface ChildRegulationReview extends ChildRegulationReviewRequest {
  id: number;
  familyId: number;
  childMemberId: number;
  windowEnd: string;
  sourceEpisodeIds: number[];
  sourceTaskIds: number[];
  evidenceCoverage: ChildRegulationEvidenceCoverage;
  taskId: number | null;
  createdAt: string;
  updatedAt: string;
}

export type ChildDecisionSourceType = 'rule_playbook' | 'rule_review' | 'regulation_review' | 'family_memory' | 'task_feedback';

export interface ChildDecisionSource {
  sourceType: ChildDecisionSourceType;
  sourceId: number;
  title: string;
  excerpt: string;
  occurredDate: string | null;
  sensitivityLevel: Sensitivity;
  matchedReason: string;
}

export interface ChildDecisionContext {
  childMemberId: number;
  query: string;
  sources: ChildDecisionSource[];
  hasMore: boolean;
  previousDecisions: ChildDecisionReplay[];
}

export interface ChildDecisionDraftRequest {
  childMemberId: number | null;
  query: string;
  decisionMode?: 'continue' | 'adjust';
  previousDecisionSessionId?: number | null;
  adjustmentReason?: TaskAdjustmentReason | null;
  adjustmentObservation?: string | null;
}

export interface ChildDecisionReplay {
  decisionSessionId: number;
  query: string;
  decisionMode: 'continue' | 'adjust';
  previousDecisionSessionId: number | null;
  adjustmentReason: TaskAdjustmentReason | null;
  actionTitle: string;
  actionStatus: TaskStatus;
  feedbackScore: number | null;
  feedbackNote: string | null;
  outcomeFeedback: TaskOutcomeFeedback | null;
  occurredDate: string | null;
  sensitivityLevel: Sensitivity;
  matchedReason: string;
  sources: ChildDecisionSource[];
}

export interface ChildDecisionDraft {
  childMemberId: number;
  query: string;
  sources: ChildDecisionSource[];
  facts: string[];
  possibleReasons: string[];
  nextActionDescription: string;
  suggestedWords: string;
  observation: string;
  confidence: number;
  clarificationQuestion: string | null;
  taskDraft: TaskDraft;
}

export interface WeeklyReportStats {
  journalDays: number;
  journalEntries: number;
  tasksCompleted: number;
  tasksSkipped: number;
  memoriesConfirmed: number;
  childRuleReviews: number;
}

export interface WeeklyReportNarrative {
  summary: string;
  highlights: string[];
  attentionPoints: string[];
  nextWeekSuggestions: string[];
}

export interface WeeklyReport {
  id: number;
  familyId: number;
  weekStart: string;
  stats: WeeklyReportStats;
  narrative: WeeklyReportNarrative | null;
  modelProvider: string | null;
  modelName: string | null;
  promptVersion: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface WeeklyReportView {
  report: WeeklyReport | null;
}

export interface WeeklyReportSummary {
  weekStart: string;
  hasNarrative: boolean;
  updatedAt: string;
}

export type TimelineItemType = 'journal' | 'memory' | 'trip' | 'report' | 'child_review';

export interface TimelineItem {
  date: string;
  type: TimelineItemType;
  refId: number;
  title: string;
  summary: string | null;
  href: string;
}

export interface TimelinePage {
  items: TimelineItem[];
  nextBefore: string | null;
  hasMore: boolean;
}

// ---- P1.16B 跨对象搜索（只读 GET /search） ----

export type SearchItemType = 'task' | 'list' | 'trip' | 'memory' | 'journal';

/**
 * 敏感日志命中时 title/snippet 为 null，仅保留日期与跳转能力；
 * 待确认记忆候选不进入搜索。
 */
export interface SearchItem {
  type: SearchItemType;
  id: number;
  title: string | null;
  snippet: string | null;
  date: string | null;
  sensitivityLevel: Sensitivity;
}

export interface SearchResponse {
  query: string;
  items: SearchItem[];
}

// ---- C 端小程序第一期（ADR 0002 / 2026-08-21 需求） ----

/** 功能可用性（GET /features）：Web 据此决定是否展示/请求 C 端相关区块。 */
export interface Features {
  cEndEnabled: boolean;
}

export interface InviteCode {
  id: number;
  codeHint: string;
  targetMemberId: number;
  targetMemberName: string;
  expiresAt: string;
  usedAt: string | null;
  disabledAt: string | null;
  createdAt: string;
  status: 'active' | 'used' | 'expired' | 'disabled';
}

export interface InviteCodeCreateRequest {
  memberId: number;
}

/** 创建响应：明文 code 只出现一次。 */
export interface CreatedInviteCode {
  id: number;
  code: string;
  targetMemberId: number;
  targetMemberName: string;
  expiresAt: string;
}

export interface MemberAccountView {
  accountId: number;
  memberId: number;
  displayName: string;
  role: MemberRole;
  familyId: number;
}

export interface AccountIdentityView {
  id: number;
  provider: string;
  providerAppId: string;
  createdAt: string;
}

export interface CFamilySummary {
  id: number;
  name: string;
  timezone: string;
}

export interface CSessionMe {
  member: MemberAccountView;
  family: CFamilySummary;
  identities: AccountIdentityView[];
}

export interface CLoginResult {
  token: string;
  member: MemberAccountView;
  family: CFamilySummary;
  joinedNow: boolean;
}

export interface CMemberAiStatus {
  cloudAllowed: boolean;
  provider: string;
  providerDisplayName: string;
  modelName: string;
  providerConfigured: boolean;
}

export type ActivityActorType = 'owner' | 'member';

export interface FamilyActivityEvent {
  id: number;
  familyId: number;
  actorType: ActivityActorType;
  actorAccountId: number | null;
  actorMemberId: number | null;
  eventType: string;
  entityType: string;
  entityId: string;
  metadata: Record<string, unknown>;
  occurredAt: string;
}
