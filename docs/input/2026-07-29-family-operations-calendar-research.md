# Family Operations Calendar Research

> Date: 2026-07-29
> Purpose: choose the next FamilyOS iteration after P1.9 without prematurely
> building a full calendar or collaboration product

## 1. Research Question

P1.9 added one confirmed preparation-list object to the existing task-based AI
Inbox. The next decision is whether FamilyOS should:

1. add family events;
2. deepen lists with templates or preferences;
3. aggregate existing tasks and lists into a daily plan;
4. return to another child-growth topic; or
5. start collaboration, reminders or external integrations.

The target remains one private household with one owner account. Market feature
parity is not the goal; the next slice must create a measurable family loop with
small implementation and privacy cost.

## 2. External Findings

### 2.1 Family calendars are primarily awareness surfaces

Research across 44 families found that household calendars are used for
coordination and shared awareness, with different families centralizing or
distributing the calendaring role differently. The important product lesson is
that the calendar is not just event storage; it is a visible answer to “who is
doing what, when and where.”

Source:
[Microsoft Research, “The Calendar is Crucial”](https://www.microsoft.com/en-us/research/publication/the-calendar-is-crucial-coordination-and-awareness-through-the-family-calendar/)

A later field trial found that digital family calendars were adopted when they
fit existing routines and were accessible where the family already needed them.
Adding a technically complete calendar does not create value if it introduces a
second maintenance routine.

Source:
[A Digital Family Calendar in the Home](https://graphicsinterface.org/proceedings/gi2007/gi2007-27/)

### 2.2 Established products combine schedules with a daily agenda

Cozi combines a shared, member-coloured calendar with a daily snapshot that
contains upcoming appointments, current to-dos and recent list items. This
suggests that the scannable day/week agenda is the useful surface; a month grid
is not required for the first FamilyOS event slice.

Source:
[Cozi Shared Family Calendar](https://www.cozi.com/calendar/)

FamilyWall similarly positions the shared calendar together with grocery lists
and to-dos. This supports connecting FamilyOS events to the existing Family Plan
surface rather than adding another primary navigation destination.

Source:
[FamilyWall Family Organizer](https://www.familywall.com/)

### 2.3 Mature calendar products expose a large complexity surface

Google family calendars include shared ownership, member editing and notification
settings. Apple event creation includes start/end times, locations, travel time,
invitees, alerts and attachments. These are useful reference fields, but they
also show why “add a calendar” is not a thin requirement.

Sources:

- [Google family calendar](https://support.google.com/families/answer/7157782?co=GENIE.Platform%3DDesktop&hl=en-uk)
- [Apple Calendar event creation](https://support.apple.com/en-gb/guide/iphone/iph3d110f84/ios)

For FamilyOS, reminders, invitations, recurrence, attachments, travel-time
calculation and external synchronization should remain outside the next slice.

### 2.4 Shared event data needs explicit consent boundaries

TimeTree's shared-calendar guidelines enumerate event title, date/time, location,
participants, notes, comments and images as shared information, and separately
describe consent for AI-based processing. FamilyOS is still single-owner, but its
event model should retain sensitivity and visible cloud permission from the
start rather than retrofitting those boundaries later.

Source:
[TimeTree Shared Calendar Guidelines](https://timetreeapp.com/intl/en/terms/shared-calendar-guidelines)

### 2.5 Scheduling automation needs structured fallback

Calendar.help's real-world deployment used structured workflows for common
requests and escalated unusual cases rather than pretending every scheduling
request could be automated. FamilyOS already has the safer equivalent:
`question` for ambiguous input and editable drafts before confirmation.

Source:
[Calendar.help: Designing a Workflow-Based Scheduling Agent with Humans in the Loop](https://arxiv.org/abs/1703.08428)

## 3. Candidate Comparison

| Candidate | Immediate value | Evidence dependency | Complexity | Decision |
| --- | --- | --- | --- | --- |
| One-off family events + 7-day agenda | Makes upcoming commitments visible and completes task/list/time coverage | Needs P1.9 proof that Family Plan is used | Medium | Plan as P1.10 |
| Daily aggregation of tasks and lists only | Lower implementation cost | Can be tested inside P1.9 self-use | Low | Fold into agenda presentation, not a standalone version |
| Reusable list templates | Reduces repeated editing | Needs repeated-list evidence from P1.9 | Low-medium | Wait |
| Explicit family planning preferences | Could improve AI draft quality | Needs measured draft-edit problems and careful sensitivity rules | Medium | Wait |
| Broader shopping/meal lists | Familiar but generic | No evidence this is the household's largest pain | Medium | Do not prioritize |
| Full calendar, reminders and sync | High coverage | Requires collaboration, notification and integration decisions | High | Explicitly later |
| Another child-growth topic | Strong core-product fit | Should be chosen from self-use evidence, not roadmap momentum | Medium-high | Keep as an alternative decision branch |

## 4. Recommended Thin Slice

Plan P1.10 as **Family Time Anchors and 7-Day Agenda**:

```text
natural language or manual entry
  -> task / list / event / question
  -> editable one-off event draft
  -> explicit confirmation
  -> upcoming 7-day agenda
```

An event is deliberately smaller than a calendar event:

- exactly one local family date;
- optional start and end time on that same date;
- optional location, notes and involved members;
- no recurrence, reminders, invitations, conflict resolution, multi-day range or
  external synchronization;
- no automatic task or list creation.

The visible product surface remains `/tasks`, shown as Family Plan. The event
view is an agenda, not a month grid. The home page may show only the next event
as secondary context below the primary family action.

## 5. Activation and Stop Rules

P1.10 planning can proceed now, but implementation should not start until:

1. the real PostgreSQL V9 -> V10 Gate passes;
2. P1.9 records enough self-use to show that Family Plan is actually opened and
   preparation lists reduce omissions; and
3. the owner confirms that one-off events are the next single object.

Stop or redirect the event direction when:

- most candidate events are already maintained in Apple/Google Calendar and
  duplicate entry creates more work;
- date/time corrections are frequent enough that manual entry is faster;
- the agenda is not opened without reminders;
- the real pain is repeated preparation content rather than schedule visibility.

If duplicate maintenance is the dominant failure, research read-only calendar
import or `.ics` export before building recurrence or two-way sync. If repeated
list editing is the dominant failure, prioritize explicit templates/preferences
instead of events.

## 6. Research Limitation

Official product pages describe feature shape, not proof that those features
will help this household. The family-calendar studies establish durable
coordination patterns but are not evidence for FamilyOS adoption. The P1.9 and
P1.10 self-use Gates therefore remain the source of truth for implementation and
further expansion.
