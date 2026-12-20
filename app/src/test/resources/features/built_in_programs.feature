Feature: Built-in workout programs
  The app must support every built-in program in every installed language and reject
  localized built-in files that drift from the canonical English structure.

  Scenario Outline: Localized built-in templates align with English
    Given the built-in template "<id>" in locale "<locale>"
    Then the built-in template is aligned with its English canonical
    And the built-in template text uses only "<locale>" text
    And the program name is "<name>"
    And the program day titles joined by comma are "<days>"

    Examples:
      | id                    | locale | name                             | days                                                     |
      | base-5x5              | en     | Base 5×5                         | Workout A,Workout B                                      |
      | base-5x5              | ko     | 기본 5×5                         | 운동 A,운동 B                                            |
      | base-5x5              | vi     | 5×5 cơ bản                       | Buổi A,Buổi B                                            |
      | base-5x5-plus         | en     | Base 5×5 Plus                    | Workout A,Workout B,Workout C                            |
      | base-5x5-plus         | ko     | 기본 5×5 Plus                    | 운동 A,운동 B,운동 C                                     |
      | base-5x5-plus         | vi     | 5×5 cơ bản Plus                  | Buổi A,Buổi B,Buổi C                                     |
      | beginner-linear-5x5   | en     | Beginner Linear 5×5              | Workout A,Workout B                                      |
      | beginner-linear-5x5   | ko     | 초보 선형 5×5                    | 운동 A,운동 B                                            |
      | beginner-linear-5x5   | vi     | 5×5 tuyến tính cho người mới     | Buổi A,Buổi B                                            |
      | upper-lower-4-day     | en     | Upper Lower 4-Day                | Upper Power,Lower Power,Upper Hypertrophy,Lower Hypertrophy |
      | upper-lower-4-day     | ko     | 상·하체 4분할                    | 상체 파워,하체 파워,상체 비대,하체 비대                  |
      | upper-lower-4-day     | vi     | Thân trên Thân dưới 4 ngày       | Thân trên sức mạnh,Thân dưới sức mạnh,Thân trên phì đại,Thân dưới phì đại |
      | push-pull-legs        | en     | Push Pull Legs 3-Day             | Push,Pull,Legs                                           |
      | push-pull-legs        | ko     | PPL 3분할                        | 밀기,당기기,하체                                         |
      | push-pull-legs        | vi     | Push Pull Legs 3 ngày            | Đẩy,Kéo,Chân                                             |

  Scenario: Base 5×5 canonical structure
    Given the built-in template "base-5x5" in locale "en"
    Then the template is valid
    And the program id is "base-5x5"
    And the program schedule is "mon,wed,fri"
    And the program has 2 days
    And the day titles are:
      | Workout A |
      | Workout B |
    And the program has exactly these exercises:
      | Day | Exercise | Type        | Sets | Target | Weight | Increment | Rest |
      | 1   | squat    | WEIGHT_REPS | 5    | 5      | 20     | null      | null |
      | 1   | bench    | WEIGHT_REPS | 5    | 5      | 20     | null      | null |
      | 1   | row      | WEIGHT_REPS | 5    | 5      | 30     | null      | null |
      | 2   | squat    | WEIGHT_REPS | 5    | 5      | 20     | null      | null |
      | 2   | ohp      | WEIGHT_REPS | 5    | 5      | 20     | null      | null |
      | 2   | deadlift | WEIGHT_REPS | 1    | 5      | 40     | null      | null |

  Scenario: Base 5×5 Plus canonical structure
    Given the built-in template "base-5x5-plus" in locale "en"
    Then the template is valid
    And the program schedule is "mon,wed,fri"
    And the program has 3 days
    And the day titles are:
      | Workout A |
      | Workout B |
      | Workout C |
    And the program has exactly these exercises:
      | Day | Exercise                       | Type        | Sets | Target | Weight | Increment | Rest |
      | 1   | squat                          | WEIGHT_REPS | 5    | 5      | 20     | null      | null |
      | 1   | bench                          | WEIGHT_REPS | 5    | 5      | 20     | null      | null |
      | 1   | row                            | WEIGHT_REPS | 5    | 5      | 30     | null      | null |
      | 1   | custom-sit-up                  | REPS        | 3    | 8      | 0      | 0         | null |
      | 2   | deadlift                       | WEIGHT_REPS | 1    | 5      | 40     | null      | null |
      | 2   | ohp                            | WEIGHT_REPS | 5    | 5      | 20     | null      | null |
      | 2   | custom-dip                     | REPS        | 5    | 5      | 0      | 0         | null |
      | 2   | custom-plank                   | TIME        | 3    | 30     | 0      | 0         | 60   |
      | 3   | custom-incline-bench-press     | WEIGHT_REPS | 3    | 8      | 20     | null      | null |
      | 3   | custom-pull-up                 | REPS        | 3    | 8      | 0      | 0         | null |
      | 3   | custom-dumbbell-bench-press    | WEIGHT_REPS | 3    | 8      | 10     | null      | null |
      | 3   | custom-dumbbell-row            | WEIGHT_REPS | 3    | 8      | 10     | null      | null |
      | 3   | custom-skullcrusher            | WEIGHT_REPS | 3    | 8      | 10     | null      | null |
      | 3   | custom-barbell-curl            | WEIGHT_REPS | 3    | 8      | 20     | null      | null |
      | 3   | custom-calf-raise              | WEIGHT_REPS | 3    | 8      | 20     | null      | null |
      | 3   | custom-pallof-press            | WEIGHT_REPS | 3    | 8      | 10     | null      | null |

  Scenario: Beginner Linear 5×5 canonical structure
    Given the built-in template "beginner-linear-5x5" in locale "en"
    Then the template is valid
    And the program schedule is "mon,wed,fri"
    And the program has 2 days
    And the day titles are:
      | Workout A |
      | Workout B |
    And the program has exactly these exercises:
      | Day | Exercise           | Type        | Sets | Target | Weight | Increment | Rest |
      | 1   | squat              | WEIGHT_REPS | 3    | 5      | 20     | null      | null |
      | 1   | bench              | WEIGHT_REPS | 3    | 5      | 20     | null      | null |
      | 1   | deadlift           | WEIGHT_REPS | 1    | 5      | 40     | null      | null |
      | 2   | squat              | WEIGHT_REPS | 3    | 5      | 20     | null      | null |
      | 2   | ohp                | WEIGHT_REPS | 3    | 5      | 20     | null      | null |
      | 2   | custom-power-clean | WEIGHT_REPS | 5    | 3      | 20     | null      | null |

  Scenario: Upper Lower 4-Day canonical structure
    Given the built-in template "upper-lower-4-day" in locale "en"
    Then the template is valid
    And the program schedule is "mon,tue,thu,fri"
    And the program has 4 days
    And the day titles are:
      | Upper Power |
      | Lower Power |
      | Upper Hypertrophy |
      | Lower Hypertrophy |
    And the program has exactly these exercises:
      | Day | Exercise                        | Type        | Sets | Target | Weight | Increment | Rest |
      | 1   | bench                           | WEIGHT_REPS | 4    | 5      | 20     | null      | null |
      | 1   | row                             | WEIGHT_REPS | 4    | 5      | 30     | null      | null |
      | 1   | ohp                             | WEIGHT_REPS | 3    | 6      | 20     | null      | null |
      | 1   | custom-lat-pulldown             | WEIGHT_REPS | 3    | 8      | 20     | null      | null |
      | 1   | custom-barbell-curl             | WEIGHT_REPS | 3    | 8      | 20     | null      | null |
      | 1   | custom-triceps-pushdown         | WEIGHT_REPS | 3    | 8      | 10     | null      | null |
      | 2   | squat                           | WEIGHT_REPS | 4    | 5      | 20     | null      | null |
      | 2   | deadlift                        | WEIGHT_REPS | 3    | 5      | 40     | null      | null |
      | 2   | custom-leg-press                | WEIGHT_REPS | 3    | 8      | 40     | null      | null |
      | 2   | custom-leg-curl                 | WEIGHT_REPS | 3    | 8      | 20     | null      | null |
      | 2   | custom-calf-raise               | WEIGHT_REPS | 4    | 10     | 20     | null      | null |
      | 3   | custom-incline-dumbbell-press   | WEIGHT_REPS | 4    | 10     | 7.5    | null      | null |
      | 3   | custom-dumbbell-row             | WEIGHT_REPS | 4    | 10     | 10     | null      | null |
      | 3   | custom-dumbbell-shoulder-press  | WEIGHT_REPS | 3    | 12     | 7.5    | null      | null |
      | 3   | custom-lateral-raise            | WEIGHT_REPS | 3    | 15     | 5      | null      | null |
      | 3   | custom-dumbbell-curl            | WEIGHT_REPS | 3    | 12     | 7.5    | null      | null |
      | 3   | custom-triceps-pushdown         | WEIGHT_REPS | 3    | 12     | 10     | null      | null |
      | 4   | squat                           | WEIGHT_REPS | 4    | 8      | 20     | null      | null |
      | 4   | custom-romanian-deadlift        | WEIGHT_REPS | 4    | 10     | 30     | null      | null |
      | 4   | custom-leg-press                | WEIGHT_REPS | 3    | 12     | 40     | null      | null |
      | 4   | custom-leg-extension            | WEIGHT_REPS | 3    | 12     | 20     | null      | null |
      | 4   | custom-leg-curl                 | WEIGHT_REPS | 3    | 12     | 20     | null      | null |
      | 4   | custom-calf-raise               | WEIGHT_REPS | 4    | 15     | 20     | null      | null |

  Scenario: Push Pull Legs canonical structure
    Given the built-in template "push-pull-legs" in locale "en"
    Then the template is valid
    And the program schedule is "mon,wed,fri"
    And the program has 3 days
    And the day titles are:
      | Push |
      | Pull |
      | Legs |
    And the program has exactly these exercises:
      | Day | Exercise                        | Type        | Sets | Target | Weight | Increment | Rest |
      | 1   | bench                           | WEIGHT_REPS | 4    | 6      | 20     | null      | null |
      | 1   | custom-dumbbell-shoulder-press  | WEIGHT_REPS | 3    | 10     | 7.5    | null      | null |
      | 1   | custom-incline-dumbbell-press   | WEIGHT_REPS | 3    | 10     | 7.5    | null      | null |
      | 1   | custom-lateral-raise            | WEIGHT_REPS | 3    | 15     | 5      | null      | null |
      | 1   | custom-triceps-pushdown         | WEIGHT_REPS | 3    | 12     | 10     | null      | null |
      | 2   | deadlift                        | WEIGHT_REPS | 3    | 5      | 40     | null      | null |
      | 2   | row                             | WEIGHT_REPS | 4    | 6      | 30     | null      | null |
      | 2   | custom-lat-pulldown             | WEIGHT_REPS | 3    | 10     | 20     | null      | null |
      | 2   | custom-face-pull                | WEIGHT_REPS | 3    | 15     | 10     | null      | null |
      | 2   | custom-dumbbell-curl            | WEIGHT_REPS | 3    | 10     | 7.5    | null      | null |
      | 3   | squat                           | WEIGHT_REPS | 4    | 6      | 20     | null      | null |
      | 3   | custom-romanian-deadlift        | WEIGHT_REPS | 3    | 8      | 30     | null      | null |
      | 3   | custom-leg-press                | WEIGHT_REPS | 3    | 10     | 40     | null      | null |
      | 3   | custom-leg-curl                 | WEIGHT_REPS | 3    | 12     | 20     | null      | null |
      | 3   | custom-calf-raise               | WEIGHT_REPS | 4    | 12     | 20     | null      | null |
      | 3   | custom-plank                    | TIME        | 3    | 30     | 0      | 0         | 60   |

  Scenario Outline: Built-in alignment rejects structure drift (<change>)
    Given the built-in template "base-5x5" in locale "ko" with change "<change>"
    Then the template is invalid with error "template.error.structure" on line 1

    Examples:
      | change          |
      | weight          |
      | sets            |
      | reps            |
      | type            |
      | increment       |
      | rest            |
      | schedule        |
      | no schedule     |
      | day count       |
      | extra day       |
      | exercise count  |
      | extra exercise  |
      | swap exercises  |
      | custom exercise |

  Scenario: Built-in template requires a canonical English template
    Given the built-in template "base-5x5" in locale "ko" without canonical English
    Then the template is invalid with error "template.error.structure" on line 1
