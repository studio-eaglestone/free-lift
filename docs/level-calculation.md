# How the strength level is calculated

FreeLift shows a strength level (Beginner, Intermediate, Advanced) as a general guide. It is not an official ranking, a population percentile, or a medical standard.

## Inputs

- Four lifts: squat, bench press, deadlift, and overhead press.
- The best successful working set for each lift. Failed sets and incomplete sets are not used.
- Bodyweight, sex, and age from **My info**.
- Lifts with no recorded sets are left out of the average. At least two lifts with data are needed.

## Estimated 1RM

Each lift uses the Epley estimate:

```text
estimated 1RM = weight x (1 + reps / 30)
```

Reps are capped at 10, because higher reps make the estimate less accurate. Before the first recorded set, the level uses starting weights and is marked as an estimate.

## Comparison standard

The thresholds are rounded from the ExRx strength standards (male, ages 18-39), as a multiple of bodyweight:

| Lift | Intermediate | Advanced |
|---|---:|---:|
| Squat | 1.50 x bodyweight | 2.00 x bodyweight |
| Bench press | 1.10 x bodyweight | 1.40 x bodyweight |
| Deadlift | 1.75 x bodyweight | 2.40 x bodyweight |
| Overhead press | 0.70 x bodyweight | 0.90 x bodyweight |

The thresholds are multiplied by:

- Sex: male 1.00, female 0.60, unspecified 0.80.
- Age: 14-17 0.80, 18-39 1.00, 40-49 0.90, 50-59 0.80, 60-69 0.70, 70+ 0.60.

For each lift, the estimated 1RM is divided by bodyweight and compared with the adjusted intermediate and advanced thresholds. The level comes from the average across the lifts that have data:

- Average below the intermediate threshold: Beginner.
- At or above intermediate but below advanced: Intermediate.
- At or above advanced: Advanced.

The percent shown is progress toward the next threshold. It does not mean "top X percent". The highest level reached is kept; the level does not go down after a break.

## Accuracy and limits

- **Estimate error:** Epley estimates from 1-6 reps are usually close, but higher reps inflate the estimate. Poor form (for example a shallow squat) still counts as a successful set.
- **Table differences:** public strength tables differ by roughly 10-25%. Another table may place the same person one level higher or lower.
- **Sex and age factors:** these are simple multipliers, not individual predictions.
- **Averaging:** one very strong lift can raise the average while another lift is still weak.
- **Past bests and bodyweight:** the app uses the best recorded set over time, so a long break does not lower the level. Changing bodyweight changes the comparison, not the history.
- **Main lifts only:** accessory exercises and custom exercises are not part of the level.

Use the level for direction and motivation. For a real max test, use a trained lifter, a good warm-up, 2-4 minutes of rest between attempts, a spotter or safety arms, and 3-5 attempts. Stop for pain, dizziness, or unusual symptoms.

## Sources

- ExRx strength standards: https://exrx.net/Testing/Weightlifting/StrengthStandards
- Strength Level standards: https://strengthlevel.com/strength-standards
- Reynolds et al. (2006), prediction of 1RM from repetitions: https://journals.lww.com/nsca-jscr/abstract/2006/08000/prediction_of_one_repetition_maximum_strength_from.20.aspx
- Grgic et al. (2020), test-retest reliability of 1RM testing: https://jissn.biomedcentral.com/articles/10.1186/s40798-020-00260-z
