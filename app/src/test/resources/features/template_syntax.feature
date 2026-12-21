Feature: Custom program template syntax
  The text template format is the main program form in FreeLift. Every field, default,
  unit, separator and error must be covered.

  Scenario: Minimal template keeps its id and uses defaults
    Given a template named "my-program" in locale "en":
      """
      name: Minimal
      ## Day 1
      Squat / 5x5
      """
    Then the template is valid
    And the program id is "my-program"
    And the program name is "Minimal"
    And the program description is blank
    And the program schedule is "none"
    And the program has 1 day
    And the day titles are:
      | Day 1 |
    And exercise 1 on day 1 has:
      | id | squat |
      | nameKey | exercise.squat |
      | type | WEIGHT_REPS |
      | sets | 5 |
      | reps | 5 |
      | weightKg | 20 |
      | incrementKg | null |
      | restSeconds | null |

  Scenario: Full exercise fields and description
    Given a template in locale "en":
      """
      name: Full
      description: Simple program
      ## Day 1
      Squat / 5x5 / 22.5kg / +2.5kg / 180s
      """
    Then the template is valid
    And the program name is "Full"
    And the program description is "Simple program"
    And exercise 1 on day 1 has:
      | id | squat |
      | nameKey | exercise.squat |
      | type | WEIGHT_REPS |
      | sets | 5 |
      | reps | 5 |
      | weightKg | 22.5 |
      | incrementKg | 2.5 |
      | restSeconds | 180 |

  Scenario: Headers are case insensitive and separators and units vary
    Given a template in locale "en":
      """
      NAME: Case
      DESCRIPTION: Caps
      SCHEDULE: MON, WED, FRI
      ## Day 1
      SQUAT / 5 X 5 / 20KG / +2,5KG / 3M
      Bench Press / 5×5 / 45LB / +5LB / 90 SEC
      """
    Then the template is valid
    And the program name is "Case"
    And the program description is "Caps"
    And the program schedule is "mon,wed,fri"
    And exercise 1 on day 1 has:
      | id | squat |
      | sets | 5 |
      | reps | 5 |
      | weightKg | 20 |
      | incrementKg | 2.5 |
      | restSeconds | 180 |
    And exercise 2 on day 1 has:
      | id | bench |
      | nameKey | exercise.bench |
      | sets | 5 |
      | reps | 5 |
      | weightKg | 20.4117 |
      | incrementKg | 2.26796 |
      | restSeconds | 90 |

  Scenario Outline: Weight values convert to kilograms
    Given a template in locale "en":
      """
      name: Weight
      ## Day 1
      Squat / 5x5 / <weight>
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | squat |
      | weightKg | <kg> |

    Examples:
      | weight | kg      |
      | 20kg   | 20      |
      | 20KG   | 20      |
      | 20     | 20      |
      | 20.5kg | 20.5    |
      | 20,5kg | 20.5    |
      | 0kg    | 0       |
      | 45lb   | 20.4117 |
      | 45LB   | 20.4117 |
      | 45 lb  | 20.4117 |
      | 2.5lb  | 1.13398 |
      | 0lb    | 0       |
      | 10     | 10      |

  Scenario Outline: Increment and rest values parse
    Given a template in locale "en":
      """
      name: Options
      ## Day 1
      Squat / 5x5 / 20kg / <increment> / <rest>
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | squat |
      | incrementKg | <incrementKg> |
      | restSeconds | <restSeconds> |

    Examples:
      | increment | rest   | incrementKg | restSeconds |
      | +2.5kg    | 180s   | 2.5         | 180         |
      | +5lb      | 3m     | 2.26796     | 180         |
      | +0kg      | 90sec  | 0           | 90          |
      | +2.5      | 180    | 2.5         | 180         |
      | + 2,5 KG  | 90 S   | 2.5         | 90          |
      | auto      | 3M     | null        | 180         |
      | AUTO      | 30초   | null        | 30          |
      | +0.5kg    | 1800s  | 0.5         | 1800        |
      | +5lb      | 30m    | 2.26796     | 1800        |

  Scenario: Blank optional fields keep their defaults
    Given a template in locale "en":
      """
      name: Optional
      ## Day 1
      Squat / 5x5 / 20kg /  / 120s
      Bench Press / 5x5 / 20kg / auto
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | squat |
      | incrementKg | null |
      | restSeconds | 120 |
    And exercise 2 on day 1 has:
      | id | bench |
      | incrementKg | null |
      | restSeconds | null |

  Scenario Outline: Bodyweight exercises track reps
    Given a template in locale "en":
      """
      name: Bodyweight
      ## Day 1
      Hanging Knee Raise / 3x8 / <weight> / 90s
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | custom-hanging-knee-raise |
      | nameKey | null |
      | type | REPS |
      | sets | 3 |
      | reps | 8 |
      | weightKg | 0 |
      | incrementKg | 0 |
      | restSeconds | 90 |

    Examples:
      | weight     |
      | bw         |
      | BW         |
      | bodyweight |
      | BodyWeight |
      | 맨몸       |

  Scenario: Bodyweight exercise without rest
    Given a template in locale "en":
      """
      name: Bodyweight
      ## Day 1
      Hanging Knee Raise / 3x8 / bw
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | custom-hanging-knee-raise |
      | type | REPS |
      | sets | 3 |
      | reps | 8 |
      | weightKg | 0 |
      | incrementKg | 0 |
      | restSeconds | null |

  Scenario Outline: Timed exercises track seconds
    Given a template in locale "en":
      """
      name: Timed
      ## Day 1
      Wall Sit / <setsField> / <rest>
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | custom-wall-sit |
      | nameKey | null |
      | type | TIME |
      | sets | <sets> |
      | reps | <seconds> |
      | weightKg | 0 |
      | incrementKg | 0 |
      | restSeconds | <restSeconds> |

    Examples:
      | setsField   | rest   | sets | seconds | restSeconds |
      | 3x30s       | 60s    | 3    | 30      | 60          |
      | 3X30S       | 1m     | 3    | 30      | 60          |
      | 3 x 30 sec  | 60     | 3    | 30      | 60          |
      | 2×45초      | 90 sec | 2    | 45      | 90          |
      | 3x30 초     | 60초   | 3    | 30      | 60          |
      | 1x3600s     | 60s    | 1    | 3600    | 60          |

  Scenario: Timed exercise without rest
    Given a template in locale "en":
      """
      name: Timed
      ## Day 1
      Wall Sit / 3x30s
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | custom-wall-sit |
      | type | TIME |
      | sets | 3 |
      | reps | 30 |
      | weightKg | 0 |
      | incrementKg | 0 |
      | restSeconds | null |

  Scenario: Sets times reps without a time unit is a weighted exercise
    Given a template in locale "en":
      """
      name: Reps
      ## Day 1
      Wall Sit / 3x30
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | custom-wall-sit |
      | type | WEIGHT_REPS |
      | sets | 3 |
      | reps | 30 |
      | weightKg | 20 |
      | incrementKg | null |
      | restSeconds | null |

  Scenario Outline: Built-in exercise names resolve to stable ids
    Given a template in locale "en":
      """
      name: Builtins
      ## Day 1
      <name> / 5x5 / 20kg
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | <id> |
      | nameKey | exercise.<id> |

    Examples:
      | name            | id       |
      | squat           | squat    |
      | SQUAT           | squat    |
      | Squat           | squat    |
      | 스쿼트          | squat    |
      | Gánh đùi        | squat    |
      | bench           | bench    |
      | Bench Press     | bench    |
      | Bench   Press   | bench    |
      | 벤치프레스      | bench    |
      | Đẩy ngực        | bench    |
      | row             | row      |
      | Bent Over Row   | row      |
      | 바벨 로우       | row      |
      | Kéo tạ đòn      | row      |
      | ohp             | ohp      |
      | OHP             | ohp      |
      | 오버헤드 프레스 | ohp      |
      | 오버헤드  프레스 | ohp     |
      | Đẩy vai         | ohp      |
      | deadlift        | deadlift |
      | Deadlift        | deadlift |
      | 데드리프트      | deadlift |
      | Kéo tạ đất      | deadlift |

  Scenario Outline: Custom exercise names get stable slugs
    Given a template in locale "en":
      """
      name: Slug
      ## Day 1
      <name> / 3x8 / 10kg
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | <id> |
      | nameKey | null |
      | name | <name> |

    Examples:
      | name          | id                    |
      | Landmine Press | custom-landmine-press |
      | Hanging Knee Raise       | custom-hanging-knee-raise        |
      | Hanging Knee Raise!      | custom-hanging-knee-raise        |
      | スクワット    | custom-スクワット     |
      | ضغط الصدر     | custom-ضغط-الصدر      |
      | ???           | custom-exercise       |
      | Café Curl     | custom-café-curl      |

  Scenario: Comments and week markers are ignored
    Given a template in locale "en":
      """
      // comment
      # Week 1
      name: Comments
      ## Day 1
      // another comment
      # note
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program has 1 day
    And the program has exactly these exercises:
      | Day | Exercise | Type        | Sets | Target | Weight | Increment | Rest |
      | 1   | squat    | WEIGHT_REPS | 5    | 5      | 20     | null      | null |

  Scenario: Whitespace and CRLF line endings are accepted
    Given a template with CRLF line endings in locale "en":
      """
      name:   Spaced Name  
        description:   Spaced description  
      ##   Day One  
        Squat   /   5x5   /   20kg   /   +2.5kg   /   120s  
      """
    Then the template is valid
    And the program name is "Spaced Name"
    And the program description is "Spaced description"
    And the day titles are:
      | Day One |
    And exercise 1 on day 1 has:
      | id | squat |
      | weightKg | 20 |
      | incrementKg | 2.5 |
      | restSeconds | 120 |

  Scenario: UTF-8 byte order mark is accepted
    Given a template with a UTF-8 BOM in locale "en":
      """
      name: BOM
      description: Saved from Windows Notepad
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "BOM"
    And the program description is "Saved from Windows Notepad"
    And the program has 1 day
    And exercise 1 on day 1 has:
      | id | squat |

  Scenario: Multiple days can repeat an exercise
    Given a template in locale "en":
      """
      name: Split
      ## Day A
      Squat / 5x5 / 20kg
      Bench Press / 5x5 / 20kg
      ## Day B
      Squat / 5x5 / 20kg
      Deadlift / 1x5 / 40kg
      """
    Then the template is valid
    And the program has 2 days
    And the day titles are:
      | Day A |
      | Day B |
    And the exercise ids on day 1 are:
      | squat |
      | bench |
    And the exercise ids on day 2 are:
      | squat |
      | deadlift |

  Scenario: Duplicate built-in exercise by another language name is rejected
    Given a template in locale "en":
      """
      name: Dup
      ## Day 1
      Squat / 5x5 / 20kg
      스쿼트 / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.duplicate_exercise" on line 4

  Scenario: Duplicate custom exercise with the same slug is rejected
    Given a template in locale "en":
      """
      name: Dup
      ## Day 1
      Wall Sit! / 3x30s / 60s
      Wall Sit / 3x30s / 60s
      """
    Then the template is invalid with error "template.error.duplicate_exercise" on line 4

  Scenario: Missing name is rejected
    Given a template in locale "en":
      """
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.missing_name"
    And the template errors are:
      | error                      | line |
      | template.error.missing_name | 1    |

  Scenario: Blank name is rejected
    Given a template in locale "en":
      """
      name:    
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.missing_name"

  Scenario: Name with only empty localized values is rejected
    Given a template in locale "en":
      """
      name: [ko]  | [en] 
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.missing_name"

  Scenario: Missing days are rejected
    Given a template in locale "en":
      """
      name: No Days
      """
    Then the template is invalid with error "template.error.no_days" on line 1
    And the template errors are:
      | error                  | line |
      | template.error.no_days | 1    |

  Scenario: Empty day is rejected
    Given a template in locale "en":
      """
      name: Empty
      ## Day 1
      ## Day 2
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.empty_day" on line 2
    And the template errors are:
      | error                     | line |
      | template.error.empty_day  | 2    |

  Scenario: Bare day heading is rejected
    Given a template in locale "en":
      """
      name: Blank Heading
      ##
      ## Day 2
      Bench Press / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.day_title" on line 2

  Scenario: Day heading with only empty localized values is rejected
    Given a template in locale "en":
      """
      name: Blank Day
      ## [en] | [ko]
      ## Day 2
      Bench Press / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.day_title" on line 2

  Scenario: Comment only template reports missing name and days
    Given a template in locale "en":
      """
      // comment only
      # another
      """
    Then the template is invalid
    And the template errors are:
      | error                       | line |
      | template.error.missing_name | 1    |
      | template.error.no_days      | 1    |

  Scenario: Exercise line without slashes is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat 5x5 20kg
      """
    Then the template is invalid with error "template.error.exercise_format" on line 3

  Scenario: Exercise with an empty name is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.exercise_format" on line 3

  Scenario: Exercise with only empty localized names is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      [ko] | [en] / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.exercise_format" on line 3

  Scenario: Exercise with seven fields is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / 5x5 / 20kg / +2.5kg / 180s / 70% / extra
      """
    Then the template is invalid with error "template.error.too_many_fields" on line 3

  Scenario: Exercise with an invalid load percent is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / 5x5 / 20kg / +2.5kg / 180s / heavy
      """
    Then the template is invalid with error "template.error.load_percent" on line 3

  Scenario: Timed exercise with too many fields is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Wall Sit / 3x30s / 60s / extra
      """
    Then the template is invalid with error "template.error.too_many_fields" on line 3

  Scenario: Bodyweight exercise with an increment field is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Hanging Knee Raise / 3x8 / bw / +2.5kg / 90s
      """
    Then the template is invalid with error "template.error.too_many_fields" on line 3

  Scenario Outline: Invalid sets and reps are rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / <value> / 20kg
      """
    Then the template is invalid with error "template.error.sets_reps" on line 3

    Examples:
      | value |
      | five  |
      | 0x5   |
      | 5x0   |
      | 5-8   |
      | 5x    |
      | 5.5x5 |
      | -1x5  |

  Scenario Outline: Invalid timed sets are rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Wall Sit / <value>
      """
    Then the template is invalid with error "template.error.sets_reps" on line 3

    Examples:
      | value    |
      | 0x30s    |
      | 3x0s     |
      | 0x0s     |
      | 3x3601s  |
      | 3x30m    |
      | 3x-30s   |

  Scenario Outline: Invalid weight values are rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / 5x5 / <weight>
      """
    Then the template is invalid with error "template.error.weight" on line 3

    Examples:
      | weight    |
      | heavy     |
      | -5kg      |
      | +20kg     |
      | 20stone   |
      | 20kgkg    |
      | 20,5.5kg  |
      | 20.kg     |
      | 20%       |

  Scenario Outline: Invalid increment values are rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / 5x5 / 20kg / <increment> / 180s
      """
    Then the template is invalid with error "template.error.increment" on line 3

    Examples:
      | increment  |
      | 2.5kg      |
      | +-1kg      |
      | +abc       |
      | ++2.5kg    |
      | +2.5stone  |
      | +          |
      | 2.5        |

  Scenario Outline: Invalid rest values are rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / 5x5 / 20kg / +2.5kg / <rest>
      """
    Then the template is invalid with error "template.error.rest" on line 3

    Examples:
      | rest   |
      | 0s     |
      | 0      |
      | soon   |
      | -30s   |
      | 1801s  |
      | 31m    |
      | 1h     |
      | 90secs |

  Scenario: Bodyweight exercise with invalid rest is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Hanging Knee Raise / 3x8 / bw / soon
      """
    Then the template is invalid with error "template.error.rest" on line 3

  Scenario: Timed exercise with invalid rest is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Wall Sit / 3x30s / soon
      """
    Then the template is invalid with error "template.error.rest" on line 3

  Scenario: Unknown header key is rejected
    Given a template in locale "en":
      """
      name: Bad
      difficulty: hard
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.unknown_line" on line 2

  Scenario: Text before the first day is rejected
    Given a template in locale "en":
      """
      name: Bad
      something
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.unknown_line" on line 2

  Scenario: Exercise before any day heading is rejected
    Given a template in locale "en":
      """
      name: Bad
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.unknown_line" on line 2

  Scenario: Exercise-style key before the first day is rejected
    Given a template in locale "en":
      """
      name: Bad
      Squat: 5x5
      """
    Then the template is invalid with error "template.error.unknown_line" on line 2

  Scenario: Header after a day heading is rejected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / 5x5 / 20kg
      description: Late
      """
    Then the template is invalid with error "template.error.exercise_format" on line 4

  Scenario: Multiple exercise errors are collected
    Given a template in locale "en":
      """
      name: Bad
      ## Day 1
      Squat / five / 20kg
      Bench Press / 5x5 / heavy
      """
    Then the template is invalid
    And the template is invalid with error "template.error.sets_reps" on line 3
    And the template is invalid with error "template.error.weight" on line 4
