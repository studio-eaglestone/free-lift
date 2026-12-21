# Warm-up Review

Status date: 2026-12-20

This note reviews the current warm-up calculator in `core/Calculator.kt` and records the sources
for the warm-up source label shown in Settings.

> Update (2026-12-21): Warm-up rows, the rest-panel warm-up target, and the workout weight lower
> limit now use the bar weight saved in **My equipment** for the current unit instead of the
> fixed 20 kg / 45 lb default. Changing the bar in Settings or from the plate calculator updates
> the warm-up sets in the same workout.

## Current behavior

`WarmupCalculator.calculate` uses today's working weight, not 1RM:

| Exercise | Warm-up sets |
| --- | --- |
| Squat, bench press, overhead press, row | empty bar × 5 → 50% × 3 → 75% × 1 |
| Deadlift | empty bar × 5 → 70% × 2 |

Sets at or below the bar, at or above the working weight, or duplicates after rounding are skipped.
Warm-up sets never count as working sets or history. Completing a warm-up set starts the 60-second
warm-up rest timer.

## Answer to "should warm-up be proportional to my working weight?"

Yes. The current calculator already uses percentages of the working weight for the loaded warm-up
sets. The empty-bar set is a fixed base, and deadlift uses a different percentage.

The numbers are not a published official standard. The closest published match is ExRx.net, which
uses an empty bar or about 50% and an optional 75% set for heavy exercises such as squat and
deadlift. The 5 → 3 → 1 rep taper resembles the ramp style used by Starting Strength and StrongLifts.
Both Starting Strength and StrongLifts publish more steps and a heavier final warm-up set than
FreeLift currently shows. The deadlift "empty bar × 5 → 70% × 2" exception is a simplified app
choice, not a published protocol.

## Strengths

- Uses working-weight percentages and keeps warm-up volume low.
- Repetitions go down as the load goes up.
- Bar-only and duplicate steps are skipped, so light working weights stay clean.
- Matches common warm-up practice: specific warm-up sets with a similar movement, 1–5 sets, and
  loads below the working weight.

## Limitations

1. **Heavy work gets a small top-end primer.** For a 5×5 working set, the last warm-up is only 75%
   for one rep. Starting Strength and StrongLifts commonly finish around 80–90% for 1–2 reps.
2. **A fixed three-step ramp is coarse at high loads.** A 300 kg squat jumps from 225 kg to 300 kg
   in one step. StrongLifts adds more warm-up sets as the weight rises.
3. **Deadlift starts from the empty bar.** Starting Strength and StrongLifts avoid empty-bar
   deadlifts because the bar starts lower and the movement changes. A bar-height or plate-height
   first step is more specific.
4. **Rest between warm-up sets is fixed at 60 seconds.** StrongLifts allows no rest between light
   warm-up sets and saves the full rest for the last warm-up and work sets. This is a possible
   follow-up improvement.
5. **Research evidence is indirect.** Controlled warm-up studies mostly test squat and bench press.
   They show that a heavier specific warm-up (around 80% of the training load) is better than a
   single very light set, but they do not prove one universal formula for all five lifts.

## Decision for this release

- Keep the current calculator unchanged for now.
- Add an accurate source label below the warm-up toggle in Settings. It must not call the recipe an
  official NSCA, Starting Strength, StrongLifts, or ExRx protocol.
- Record the possible next step: a slightly longer percentage ramp (for example empty bar → 50% →
   65% → 80% → 85–90%) with deadlift/row starting at plate height, plus an optional "no rest
  between warm-up sets" behavior. That change needs its own review and tests.

## Sources

- NSCA, "Introduction to Dynamic Warm-Up" — https://www.nsca.com/education/articles/kinetic-select/introduction-to-dynamic-warm-up
- ExRx, "Warm-up" — https://exrx.net/ExInfo/WarmUp
- ExRx, "Workload Adjustment" — https://exrx.net/WorkoutTools/WorkloadAdjustment
- Starting Strength, Niki Sims, "Our warm-up is...a warm-up" — https://startingstrength.com/training/our-warm-up-is-a-warm-up
- StrongLifts Support, "How does the StrongLifts warmup calculator work?" — https://support.stronglifts.com/article/87-warmup
- StrongLifts, "How to Bench Press with Proper Form" — https://stronglifts.com/bench-press/
- Ribeiro et al., "The Role of Specific Warm-up during Bench Press and Squat Exercises: A Novel Approach" — https://pmc.ncbi.nlm.nih.gov/articles/PMC7558980/
- Viveiros et al., "High-load and low-volume warm-up increases performance in a resistance training session" — https://pubmed.ncbi.nlm.nih.gov/39593476
- Stronger By Science, Milo Wolf, "Heavier warm-ups are best, new study suggests" — https://www.strongerbyscience.com/heavier-warm-ups
- Stronger By Science, Jesse Irizarry, "Your Warm-up Doesn't Need to Be That Complicated" — https://www.strongerbyscience.com/warm-up/
- Grgic et al., "Test–Retest Reliability of the One-Repetition Maximum (1RM) Strength Assessment: a Systematic Review" — https://pmc.ncbi.nlm.nih.gov/articles/PMC7367986
- "Acute Effects of Resistance Training Warm-Up and Re-Warm-Up on Dynamic Strength Performance: A Scoping Review" — https://link.springer.com/article/10.1007/s42978-025-00361-9
