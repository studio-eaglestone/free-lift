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
      | madcow-5x5            | en     | Madcow 5×5                       | Monday · Heavy,Wednesday · Light,Friday · Medium        |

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
