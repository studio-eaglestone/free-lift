Feature: Program schedule metadata
  A template can set weekdays or an interval schedule. Invalid schedules fail on the
  schedule line and never produce a program.

  Scenario Outline: Weekday schedules parse into ISO weekdays
    Given a template in locale "en":
      """
      name: Schedule
      schedule: <raw>
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program schedule is "<normalized>"

    Examples:
      | raw                          | normalized             |
      | mon,wed,fri                  | mon,wed,fri            |
      | MON, WED, FRI                | mon,wed,fri            |
      | monday,tuesday,thursday,friday | mon,tue,thu,fri      |
      | mon tue wed thu fri sat sun  | mon,tue,wed,thu,fri,sat,sun |
      | mon/tue/thu/fri              | mon,tue,thu,fri        |
      | mon·wed·fri                  | mon,wed,fri            |
      | tues,thur,thurs              | tue,thu                |
      | sun                          | sun                    |
      | mon,mon,mon                  | mon                    |
      | wed,mon,fri                  | mon,wed,fri            |
      | Sunday, Saturday             | sat,sun                |
      | MONDAY                       | mon                    |
      | monday,                      | mon                    |

  Scenario Outline: Interval schedules parse one to seven days
    Given a template in locale "en":
      """
      name: Schedule
      schedule: <raw>
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program schedule is "<normalized>"

    Examples:
      | raw              | normalized |
      | interval 1       | interval 1 |
      | interval 2       | interval 2 |
      | interval 7       | interval 7 |
      | interval 2 days  | interval 2 |
      | interval 3day    | interval 3 |
      | INTERVAL 4 Days  | interval 4 |
      | interval   5     | interval 5 |

  Scenario Outline: Invalid schedules are rejected on the schedule line
    Given a template in locale "en":
      """
      name: Schedule
      schedule: <raw>
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.schedule" on line 2

    Examples:
      | raw                 |
      | someday             |
      | interval            |
      | interval 0          |
      | interval 8          |
      | interval -1         |
      | interval 3 weeks    |
      | interval 2.5        |
      | interval 2 days off |
      | mon, funday         |
      | ,                   |
      | 월,수,금            |

  Scenario: Empty schedule value is rejected
    Given a template in locale "en":
      """
      name: Schedule
      schedule:
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is invalid with error "template.error.schedule" on line 2

  Scenario: Schedule is optional
    Given a template in locale "en":
      """
      name: No Schedule
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program schedule is "none"

  Scenario: The last schedule header wins
    Given a template in locale "en":
      """
      name: Last Schedule
      schedule: mon,wed,fri
      schedule: interval 2
      ## Day 1
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program schedule is "interval 2"
