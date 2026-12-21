# Ready-made timetables (developer guide)

Every `*.json` file in this folder is a timetable that students can load from **Setup → choose branch**.
Drop a new file here, push, and the next build ships it — no code change needed.
A unit test (`TemplatesTest`) checks every file in this folder on every build, so a typo fails the build instead of the app.

## File format

```json
{
  "id": "eee-sem5-demo",          // unique, lowercase, no spaces
  "level": "engg",                // engg | poly | iti | iit | other
  "branch": "EEE",                // must match the branch name in the app's branch list (case-insensitive)
  "semester": "5",                // optional
  "title": "EEE · Semester 5",    // shown on the card
  "note": "Optional line shown under the title",
  "lunch": { "start": "13:20", "end": "14:00" },   // optional

  "subjects": [
    { "key": "ps", "name": "Power Systems II", "code": "EE501", "teacher": "" },
    { "key": "psl", "name": "Power Systems Lab", "code": "EE592", "kind": "lab", "labW": 1 }
  ],

  "timetable": {                  // 1 = Monday ... 6 = Saturday. Sunday is always a holiday.
    "1": [
      { "subject": "ps", "start": "10:00", "end": "10:50", "room": "A-101" },
      { "subject": "em", "start": "10:50", "end": "12:30", "lectures": 2 }   // double lecture = 2 attendance
    ]
  }
}
```

## Rules

- `kind` is `lecture` (default) or `lab`. A lab counts as `labW` attendance (default 1).
- For lectures the attendance is `lectures` if given, otherwise (end − start) ÷ lecture length (50 min), rounded.
- Classes on a day must not overlap and must not run into the lunch break.
- Branch names for each level are listed in `core/Branches.kt`. Use exactly one of them (e.g. `EEE`, `ME`, `CSE`, `Electrician`).
- Add one file per branch per semester (and per college/university if the routine differs), e.g. `eee-sem3.json`, `cse-sem3.json`.
  Several files for the same branch are fine — the student sees all of them and picks one.
