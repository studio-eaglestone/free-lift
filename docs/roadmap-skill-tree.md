# Roadmap as a skill-tree guide

Status: implemented (P0 recommendation layer).

## Problem

The roadmap and the program list both selected built-in programs. Picking Madcow 5×5 in the browse list and picking the intermediate stage in the roadmap led to the same program, so the two paths overlapped. The roadmap also did not use the user's strength level or training results to give advice.

## Direction

The roadmap is a guide, not another program picker:

- It looks at the user's strength level, recent stalls and finished training blocks.
- It suggests the next program with a reason and a preview of the exercises in that program.
- Built-in programs stay in one place only: the roadmap. The program browse list holds user programs.
- The user still confirms before anything changes. History, weights, goals and schedules are kept.

## Research basis

- **Training stage is not strength level.** ACSM (2009) describes novice, intermediate and advanced training status with different progression needs, and a 2017 paper notes strength alone cannot classify training status (Buckner et al.). The app therefore keeps the strength level and the roadmap suggestion separate and uses both only as advice.
- **Base 5×5 (linear 5×5).** Add weight after each successful workout. This fits novice lifters until session-to-session progress stops.
- **Madcow 5×5 (weekly progression).** A fixed heavy/light/medium week: squat three times, bench and row on Monday and Friday, press and deadlift on Wednesday. Friday's triple drives next Monday's 5-rep top set (about +2.5% per week). Sources: Madcow 5×5 guide (violentzen.com), StrongLifts Madcow guide, PowerliftingToWin review. It is a program with its own days, not a generic rule for any 3-day split.
- **Advanced 5×5 Cycle 5/3/1-style.** A four-week block with 85%, 90%, 95% and a 60% deload week, based on a training max. Wendler's 5/3/1 uses training-max cycles and a deload week. The app's version is a simplified cycle.

## Recommendation rules

Priority order, first match wins:

1. **Finished block** (beginner 12-week cycle, intermediate 8–12 weeks, or advanced 4-week cycle) → recommend the next stage. Reason: "이번 진행을 마쳤어요."
2. **Strength level above the current stage** (for example intermediate or advanced level while on beginner) → recommend the next stage. Reason: "근력 레벨이 {rank}예요."
3. **Stalled** (same weight for three non-deload sessions with a failed set) → recommend the next stage. Reason: "같은 무게에서 막혔어요."
4. Otherwise: no recommendation. The user stays on the current stage.
5. At the advanced stage there is no next stage, so there is no recommendation.

## UX

- Top card "다음 추천": recommended stage name, one-line reason, "이런 운동을 해요" preview of the program days, the rule line and a primary "이 프로그램 시작" button. The existing confirmation dialog opens first.
- Stage cards stay compact: name, badge ("지금 여기" or "추천"), one-line rule, progress if current.
- "자세히" opens: exercise preview, who it is for, how it works, goal, next-stage criteria.
- Starting a non-recommended stage is still possible from inside its details, so the user is not locked in.
- While a workout is in progress, starting a stage is disabled with a short message.

## Not done

- The recommendation does not auto-switch programs.
- Custom 3-day splits are not automatically given Madcow's weekly rule. A copy made from Madcow keeps the weekly rule; a fresh custom program uses linear progression. A future step can let users pick a progression rule per program.
