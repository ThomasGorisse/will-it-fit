import Foundation

/// Where the app stands with the App Store rating prompt. An answer is a check screen opened
/// (a verdict seen). Same rules as Android's `ReviewPolicy`, so both stores ask alike.
public struct ReviewState: Codable, Equatable, Sendable {
  /// Answers the person got, in the app's life.
  public var answers: Int
  /// Prompts requested. Apple never says whether it showed or whether the person rated.
  public var requests: Int
  /// When the last request was made; nil when none was.
  public var lastRequestAt: Date?
  /// `answers` when the last request was made.
  public var answersAtLastRequest: Int

  public init(answers: Int = 0, requests: Int = 0, lastRequestAt: Date? = nil, answersAtLastRequest: Int = 0) {
    self.answers = answers
    self.requests = requests
    self.lastRequestAt = lastRequestAt
    self.answersAtLastRequest = answersAtLastRequest
  }
}

/// When to ask for a rating: back home, after the second answer, then once more for someone who
/// keeps using the app, five answers and two months later. Never more than twice: Apple keeps its
/// own limit of three prompts a year too, and a third ask would only be noise.
public enum ReviewPolicy {
  public static let firstAfterAnswers = 2
  public static let againAfterAnswers = 5
  public static let againAfter: TimeInterval = 60 * 24 * 60 * 60
  public static let maxRequests = 2

  public static func shouldAsk(_ state: ReviewState, now: Date) -> Bool {
    if state.requests >= maxRequests { return false }
    guard state.requests > 0, let last = state.lastRequestAt else { return state.answers >= firstAfterAnswers }
    return state.answers - state.answersAtLastRequest >= againAfterAnswers && now.timeIntervalSince(last) >= againAfter
  }

  /// The state once the prompt was requested.
  public static func requested(_ state: ReviewState, now: Date) -> ReviewState {
    ReviewState(answers: state.answers, requests: state.requests + 1, lastRequestAt: now, answersAtLastRequest: state.answers)
  }

  static let key = "reviewState"

  public static func load(_ defaults: UserDefaults) -> ReviewState {
    defaults.data(forKey: key).flatMap { try? JSONDecoder().decode(ReviewState.self, from: $0) } ?? ReviewState()
  }

  public static func save(_ state: ReviewState, _ defaults: UserDefaults) {
    if let data = try? JSONEncoder().encode(state) { defaults.set(data, forKey: key) }
  }
}
