# Accessibility Review (NFR-003)

**Scope**: Core workflows in `frontend/src/features/` (`auth`, `tasks`, `board`, `notifications`, `recommendations`, `analytics`) against NFR-003 (keyboard navigation and assistive-technology perceivable labels, using WCAG 2.2 as a review reference).

## Checklist & Verification Summary

| Feature | Keyboard Operation | Accessible Names & Live Announcements | Status |
|---|---|---|---|
| Authentication (`AuthWorkspace.tsx`) | Native `<form>`, `<input>`, `<button>`, and `<Link>` elements; visible `:focus-visible` outline (`styles.css`). | Explicit `<label>` wrapping every input; errors announced via `role="alert"`; confirmations announced via `role="status"`. | Verified by `auth.test.tsx` |
| Tasks (`TasksPage.tsx`) | Keyboard-operable create, filter, inline edit, save, cancel, and delete controls. | Every input/select/textarea has an explicit label; loading/error states use `role="status"` / `role="alert"`. | Verified by `tasks.test.tsx` |
| Board (`BoardPage.tsx`) | Keyboard `<select>` status transitions (`To Do`, `In Progress`, `Done`) instead of pointer-only drag-and-drop; keyboard category create/rename/delete buttons. | `aria-label="Move status for <title>"`, `aria-label="Rename category <name>"`, `aria-label="Delete category <name>"`; column headings `To Do`, `In Progress`, `Done`. | Verified by `board.test.tsx` |
| Notifications (`NotificationsPage.tsx`) | Keyboard `Mark read`, `Mark all read`, and `Retry` buttons. | Status text conveys `Unread` / `Read` non-color cues alongside badges; errors use `role="alert"`. | Verified by `notifications.test.tsx` |
| AI Recommendations (`RecommendationsPage.tsx`) | Keyboard consent grant/revoke, generate, choose-to-act, and dismiss buttons. | Explicit disclosure text and disclosed field list precede consent action; status changes announced via `role="status"`. | Verified by `recommendations.test.tsx` |
| Analytics (`AnalyticsPage.tsx`) | Keyboard date inputs and `Apply range` submit button. | Metric tiles expose `aria-label` (`Tasks created`, `Tasks completed`, `Completion rate`, `Overdue tasks`); unavailable completion rate rendered as text. | Verified by `analytics.test.tsx` |

## Remaining Manual / Browser Checks

- Automated Vitest/RTL unit tests verify accessible roles, labels, and keyboard form/select interactions.
- Full assistive-technology screen-reader pass (NVDA/VoiceOver) and Playwright execution against a live backend remain recommended prior to production release.
