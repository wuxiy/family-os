export type MemberRole = 'father' | 'mother' | 'child' | 'grandmother' | 'other';
export type Mood = 'relaxed' | 'tired' | 'anxious' | 'happy' | 'angry' | 'sad';
export type Sensitivity = 'normal' | 'private' | 'sensitive';
export type SuggestionStatus = 'pending' | 'done' | 'skipped';
export type CandidateStatus = 'pending' | 'confirmed' | 'rejected';
export type TaskStatus = 'pending' | 'done' | 'skipped' | 'archived';
export type TaskSourceType = 'ai_suggestion' | 'ai_inbox' | 'manual' | 'child_rule_review';
export type ChildTopicStatus = 'active' | 'archived';
export type ChildTopicCategory = 'rule_building';
export type ChildEntryIntensity = 'low' | 'medium' | 'high';
export type ChildRuleExperimentStatus = 'active' | 'completed' | 'paused' | 'archived';
export type ChildRuleDecision = 'continue' | 'adjust' | 'pause';
export type MemorySourceType = 'ai_summary' | 'child_rule_review';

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
  feedbackScore: number;
  feedbackNote?: string | null;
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
}

export interface TaskDraftRequest {
  input: string;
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

export interface ChildEntryDraftRequest {
  topicId: number;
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
}
