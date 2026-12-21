Feature: Program localization
  Custom programs can localize text with [locale] tags or with the legacy untagged
  Korean | English | Vietnamese order. Exercise IDs must not change with the app language.

  Scenario Outline: Locale tags pick the requested language
    Given a template in locale "<locale>":
      """
      name: [ko] 나만의 운동 | [en] My Workout | [vi] Chương trình của tôi | [ja] 私のプログラム
      description: [ko] 한국어 설명 | [en] English description | [vi] Mô tả tiếng Việt | [ja] 説明
      ## [ko] 운동 A | [en] Workout A | [vi] Buổi A | [ja] ワークアウト A
      [ko] 월 싯 | [en] Wall Sit | [vi] Wall Sit | [ja] ウォールシット / 3x30s / 60s
      """
    Then the template is valid
    And the program name is "<name>"
    And the program description is "<description>"
    And the day titles are:
      | <day> |
    And exercise 1 on day 1 has:
      | id | custom-wall-sit |
      | name | <exercise> |
      | type | TIME |
      | sets | 3 |
      | reps | 30 |
      | restSeconds | 60 |

    Examples:
      | locale | name             | description       | day        | exercise |
      | ko     | 나만의 운동      | 한국어 설명       | 운동 A     | 월 싯   |
      | ko-KR  | 나만의 운동      | 한국어 설명       | 운동 A     | 월 싯   |
      | ko_KR  | 나만의 운동      | 한국어 설명       | 운동 A     | 월 싯   |
      | en     | My Workout       | English description | Workout A | Wall Sit  |
      | en-US  | My Workout       | English description | Workout A | Wall Sit  |
      | vi     | Chương trình của tôi | Mô tả tiếng Việt | Buổi A | Wall Sit |
      | vi-VN  | Chương trình của tôi | Mô tả tiếng Việt | Buổi A | Wall Sit |
      | ja     | 私のプログラム   | 説明              | ワークアウト A | ウォールシット |
      | ja-JP  | 私のプログラム   | 説明              | ワークアウト A | ウォールシット |
      | fr     | My Workout       | English description | Workout A | Wall Sit  |
      | th-TH  | My Workout       | English description | Workout A | Wall Sit  |

  Scenario Outline: Region specific tags match base language requests
    Given a template in locale "<locale>":
      """
      name: [ko-KR] 한국어 프로그램 | [en-US] English Program
      description: [ko-KR] 한국어 설명 | [en-US] English description
      ## [ko-KR] 운동 | [en-US] Workout
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "<name>"
    And the program description is "<description>"
    And the day titles are:
      | <day> |

    Examples:
      | locale | name             | description        | day      |
      | ko     | 한국어 프로그램  | 한국어 설명        | 운동     |
      | ko-KR  | 한국어 프로그램  | 한국어 설명        | 운동     |
      | ko_KR  | 한국어 프로그램  | 한국어 설명        | 운동     |
      | en     | English Program  | English description | Workout |
      | en-US  | English Program  | English description | Workout |
      | en-GB  | English Program  | English description | Workout |
      | fr     | English Program  | English description | Workout |

  Scenario Outline: Legacy untagged text uses Korean English Vietnamese order
    Given a template in locale "<locale>":
      """
      name: 나만의 운동 | My Workout | Chương trình của tôi
      description: 한국어 설명 | English description | Mô tả tiếng Việt
      ## 운동 A | Workout A | Buổi A
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "<name>"
    And the program description is "<description>"
    And the day titles are:
      | <day> |

    Examples:
      | locale | name             | description       | day        |
      | ko     | 나만의 운동      | 한국어 설명       | 운동 A     |
      | ko-KR  | 나만의 운동      | 한국어 설명       | 운동 A     |
      | en     | My Workout       | English description | Workout A |
      | vi     | Chương trình của tôi | Mô tả tiếng Việt | Buổi A |
      | vi-VN  | Chương trình của tôi | Mô tả tiếng Việt | Buổi A |
      | fr     | My Workout       | English description | Workout A |
      | ja     | My Workout       | English description | Workout A |

  Scenario Outline: Legacy two-part text falls back correctly
    Given a template in locale "<locale>":
      """
      name: 한국어 이름 | English Name
      description: 한국어 설명 | English description
      ## 운동 | Workout
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "<name>"
    And the program description is "<description>"
    And the day titles are:
      | <day> |

    Examples:
      | locale | name        | description         | day     |
      | ko     | 한국어 이름 | 한국어 설명         | 운동    |
      | en     | English Name | English description | Workout |
      | vi     | English Name | English description | Workout |
      | fr     | English Name | English description | Workout |

  Scenario Outline: Legacy text with an empty English part falls back to Korean
    Given a template in locale "<locale>":
      """
      name: 한국어 이름 || Tiếng Việt
      ## 날짜 || Buổi
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "<name>"
    And the day titles are:
      | <day> |

    Examples:
      | locale | name        | day   |
      | en     | 한국어 이름 | 날짜  |
      | ko     | 한국어 이름 | 날짜  |
      | vi     | Tiếng Việt  | Buổi  |
      | fr     | 한국어 이름 | 날짜  |

  Scenario Outline: Mixed tagged and untagged text ignores untagged parts
    Given a template in locale "<locale>":
      """
      name: Plain | [en] Tagged
      ## Day
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "Tagged"

    Examples:
      | locale |
      | ko     |
      | en     |
      | vi     |

  Scenario Outline: First tag for a language wins
    Given a template in locale "<locale>":
      """
      name: [ko] 첫째 | [ko] 둘째 | [en] First
      description: [ko] 설명 하나 | [ko] 설명 둘
      ## [ko] 운동 | [ko] 두번째 운동 | [en] Workout
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "<name>"
    And the program description is "<description>"
    And the day titles are:
      | <day> |

    Examples:
      | locale | name   | description | day     |
      | ko     | 첫째   | 설명 하나   | 운동    |
      | en     | First  | 설명 하나   | Workout |

  Scenario: Fallback uses the first tag when neither requested language nor English exists
    Given a template in locale "de":
      """
      name: [ja] 日本語 | [fr] Français
      description: [ja] 説明 | [fr] Description
      ## [ja] 日 | [fr] Jour
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "日本語"
    And the program description is "説明"
    And the day titles are:
      | 日 |

  Scenario Outline: Empty requested language value falls back to English
    Given a template in locale "<locale>":
      """
      name: [ko]  | [en] English Name
      description: [ko]  | [en] English description
      ## [ko]  | [en] English Day
      Squat / 5x5 / 20kg
      """
    Then the template is valid
    And the program name is "English Name"
    And the program description is "English description"
    And the day titles are:
      | English Day |

    Examples:
      | locale |
      | ko     |
      | de     |
      | en     |

  Scenario Outline: Tagged exercise names localize while built-in ids stay stable
    Given a template in locale "<locale>":
      """
      name: Bilingual
      ## Day
      [ko] 월 싯 | [en] Wall Sit / 3x30s / 60s
      [ko] 스쿼트 | [en] Squat / 5x5 / 20kg
      """
    Then the template is valid
    And exercise 1 on day 1 has:
      | id | custom-wall-sit |
      | name | <plank> |
      | type | TIME |
      | sets | 3 |
      | reps | 30 |
      | restSeconds | 60 |
    And exercise 2 on day 1 has:
      | id | squat |
      | nameKey | exercise.squat |

    Examples:
      | locale | plank  |
      | ko     | 월 싯 |
      | en     | Wall Sit  |
      | vi     | Wall Sit  |
      | ja     | Wall Sit  |

  Scenario Outline: Tagged custom exercises keep stable Unicode ids across languages
    Given a template in locale "<locale>":
      """
      name: Bilingual
      ## Day
      [ko] 월 싯 | [en] Wall Sit / 3x30 / 0kg
      [ja] スクワット / 5x5 / 20kg
      [ar] ضغط الصدر / 5x5 / 20kg
      [ar] ضغط الكتف / 5x5 / 20kg
      """
    Then the template is valid
    And the exercise ids on day 1 are:
      | custom-wall-sit |
      | custom-スクワット |
      | custom-ضغط-الصدر |
      | custom-ضغط-الكتف |
    And exercise 1 on day 1 has:
      | id | custom-wall-sit |
      | name | <plankName> |
    And exercise 2 on day 1 has:
      | name | <jaName> |
    And exercise 3 on day 1 has:
      | name | ضغط الصدر |
    And exercise 4 on day 1 has:
      | name | ضغط الكتف |

    Examples:
      | locale | plankName | jaName    |
      | ko     | 월 싯    | スクワット |
      | en     | Wall Sit     | スクワット |
      | ja     | Wall Sit     | スクワット |
      | ar     | Wall Sit     | スクワット |
      | vi     | Wall Sit     | スクワット |
