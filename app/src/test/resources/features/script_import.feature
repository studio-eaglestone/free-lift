Feature: Program script import
  Text copied from a program script is converted into a FreeLift template. The parser
  accepts script days and exercise lines, skips unsupported lines, rejects non-script
  input and the generated template must parse as a valid FreeLift program.

  Scenario: Standard program script parses into days and exercises
    Given a program script:
      """
      # Week 1
      ## Workout A
      Squat / 5x5 / 67.5kg / warmup: 1x5 20kg, 1x3 50%, 1x1 75% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
      Bench Press / 5x5 / 62.5kg / warmup: 1x5 20kg, 1x3 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
      Bent Over Row / 5x5 / 52.5kg / warmup: 1x5 20kg, 1x3 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)

      ## Workout B
      Squat / 5x5 / 70kg / warmup: 1x5 20kg, 1x3 50%, 1x1 75%
      Overhead Press / 5x5 / 45kg / warmup: 1x5 20kg, 1x3 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
      Deadlift / 1x5 / 77.5kg / warmup: 1x5 40kg, 1x2 70% / progress: lp(2.5kg, 1, 0, 10%, 2, 0)
      """
    Then the program script has 2 days
    And the script day titles are:
      | Workout A |
      | Workout B |
    And the script day 1 exercise names are:
      | Squat |
      | Bench Press |
      | Bent Over Row |
    And the script day 2 exercise names are:
      | Squat |
      | Overhead Press |
      | Deadlift |
    And script exercise 1 on day 1 has:
      | name | Squat |
      | sets | 5 |
      | reps | 5 |
      | weightValue | 67.5 |
      | weightUnit | kg |
      | incrementValue | 2.5 |
      | incrementUnit | kg |
      | builtInId | squat |
    And script exercise 2 on day 1 has:
      | name | Bench Press |
      | builtInId | bench |
      | incrementValue | 2.5 |
    And script exercise 3 on day 1 has:
      | name | Bent Over Row |
      | builtInId | row |
    And script exercise 1 on day 2 has:
      | name | Squat |
      | sets | 5 |
      | reps | 5 |
      | weightValue | 70 |
      | incrementValue | null |
      | incrementUnit | kg |
    And script exercise 3 on day 2 has:
      | name | Deadlift |
      | sets | 1 |
      | reps | 5 |
      | weightValue | 77.5 |
      | builtInId | deadlift |

  Scenario: Custom increment field is supported
    Given a program script:
      """
      ## Day A
      Squat / 5x5 / 60kg / increment: 5lb
      """
    Then the program script has 1 day
    And script exercise 1 on day 1 has:
      | name | Squat |
      | weightValue | 60 |
      | weightUnit | kg |
      | incrementValue | 5 |
      | incrementUnit | lb |

  Scenario Outline: Script weight fields parse with units
    Given a program script:
      """
      ## Day A
      Squat / 5x5 / <field>
      """
    Then the program script has 1 day
    And script exercise 1 on day 1 has:
      | weightValue | <value> |
      | weightUnit | <unit> |

    Examples:
      | field  | value | unit |
      | 60kg   | 60    | kg   |
      | 45lb   | 45    | lb   |
      | 52,5KG | 52.5  | kg   |
      | 40     | 40    | kg   |
      | 67.5kg | 67.5  | kg   |

  Scenario: Script exercise without a weight field has no weight
    Given a program script:
      """
      ## Day A
      Squat / 5x5
      """
    Then the program script has 1 day
    And script exercise 1 on day 1 has:
      | name | Squat |
      | weightValue | null |
      | weightUnit | kg |

  Scenario Outline: Script sets and reps formats parse
    Given a program script:
      """
      ## Day A
      Squat / <raw> / 60kg
      """
    Then the program script has 1 day
    And script exercise 1 on day 1 has:
      | sets | <sets> |
      | reps | <reps> |

    Examples:
      | raw     | sets | reps |
      | 5x5     | 5    | 5    |
      | 5X5     | 5    | 5    |
      | 5×5     | 5    | 5    |
      | 5 x 5   | 5    | 5    |
      | 5x5-8   | 5    | 5    |
      | 5x5~8   | 5    | 5    |
      | 1x5     | 1    | 5    |
      | 50x200  | 50   | 200  |

  Scenario: Unsupported script lines are skipped
    Given a program script:
      """
      ## Day A
      Squat / 5x5 / 60kg
      invalid line without slashes
      Bench Press / five / 60kg
      Bent Over Row / 5x5 / 60kg
      Squat: paused / 5x5 / 60kg
      Overhead Press / 51x5 / 60kg
      Deadlift / 5x201 / 60kg
      Wall Sit / 0x5 / 60kg
      """
    Then the program script has 1 day
    And the script day 1 exercise names are:
      | Squat |
      | Bent Over Row |

  Scenario: Script comments, blank lines, day labels and empty days are handled
    Given a program script:
      """
      text before first day is skipped
      # comment before first day

      ## Workout A | Extra label
      Squat / 5x5 / 60kg
      # comment inside day
      ## Workout B
      Bench Press / 5x5 / 60kg
      ## Empty Day
      """
    Then the program script has 2 days
    And the script day titles are:
      | Workout A |
      | Workout B |

  Scenario: Empty day at the start is skipped
    Given a program script:
      """
      ## Empty
      ## Workout A
      Squat / 5x5 / 60kg
      """
    Then the program script has 1 day
    And the script day titles are:
      | Workout A |

  Scenario: Script with a UTF-8 BOM and CRLF line endings parses
    Given a program script with a UTF-8 BOM and CRLF line endings:
      """
      # Week 1
      ## Workout A
      Squat / 5x5 / 60kg / progress: lp(2.5kg)
      """
    Then the program script has 1 day
    And the script day titles are:
      | Workout A |
    And script exercise 1 on day 1 has:
      | name | Squat |
      | weightValue | 60 |
      | incrementValue | 2.5 |

  Scenario: Plain text without day headings is rejected
    Given a program script:
      """
      hello world
      """
    Then the program script is rejected

  Scenario: Empty script is rejected
    Given an empty program script
    Then the program script is rejected

  Scenario: Empty day heading is rejected
    Given a program script:
      """
      ##
      Squat / 5x5 / 20kg
      """
    Then the program script is rejected

  Scenario: Template headers before the first script day are rejected
    Given a program script:
      """
      name: My Program
      ## Workout A
      Squat / 5x5 / 20kg
      """
    Then the program script is rejected

  Scenario: Script with a day heading but no valid exercises is rejected
    Given a program script:
      """
      ## Workout A
      not an exercise
      Squat / bad / 20kg
      """
    Then the program script is rejected

  Scenario: Generated script template has the exact template format
    Given a program script:
      """
      ## Day A
      Squat / 5x5 / 67.5kg / progress: lp(2.5kg)
      Bench Press / 5x5 / 45lb / increment: 2.5kg
      Bent Over Row / 5x5
      ## Day B
      Deadlift / 1x5 / 70
      """
    When I generate a template named "My Script" with description "Imported" from the parsed script
    Then the generated template is:
      """
      name: My Script
      description: Imported
      # Week 1
      ## Day A
      Squat / 5x5 / 67.5kg / +2.5kg
      Bench Press / 5x5 / 45lb / +2.5kg
      Bent Over Row / 5x5 / 20kg

      ## Day B
      Deadlift / 1x5 / 70kg
      """

  Scenario: Generated script template parses as a valid program
    Given a program script:
      """
      ## Workout A
      Squat / 5x5 / 67.5kg / progress: lp(2.5kg)
      Bench Press / 5x5 / 45lb / progress: lp(2.5kg)
      Bent Over Row / 5x5 / 52.5kg
      ## Workout B
      Squat / 5x5 / 70kg
      Overhead Press / 5x5 / 45kg / progress: lp(2.5kg)
      Deadlift / 1x5 / 77.5kg / progress: lp(2.5kg)
      """
    When I generate a template named "5x5 Strength" with description "" from the parsed script
    And the generated template parses in locale "ko"
    Then the template is valid
    And the program name is "5x5 Strength"
    And the program description is blank
    And the program has 2 days
    And the exercise ids on day 1 are:
      | squat |
      | bench |
      | row |
    And the exercise ids on day 2 are:
      | squat |
      | ohp |
      | deadlift |
    And exercise 1 on day 1 has:
      | weightKg | 67.5 |
      | incrementKg | 2.5 |
    And exercise 2 on day 1 has:
      | weightKg | 20.4117 |
      | incrementKg | 2.5 |
    And exercise 3 on day 1 has:
      | weightKg | 52.5 |
      | incrementKg | null |
    And exercise 1 on day 2 has:
      | weightKg | 70 |
      | incrementKg | null |
    And exercise 3 on day 2 has:
      | weightKg | 77.5 |
      | incrementKg | 2.5 |
