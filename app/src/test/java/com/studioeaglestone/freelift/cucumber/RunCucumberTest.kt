package com.studioeaglestone.freelift.cucumber

import io.cucumber.junit.Cucumber
import io.cucumber.junit.CucumberOptions
import org.junit.runner.RunWith

@RunWith(Cucumber::class)
@CucumberOptions(
    features = ["classpath:features"],
    glue = ["com.studioeaglestone.freelift.cucumber"],
    plugin = ["pretty"],
)
class RunCucumberTest
