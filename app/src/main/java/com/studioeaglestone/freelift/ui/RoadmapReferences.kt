package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.i18n.AppStrings

enum class ReferenceCategory(val key: String) {
    PROGRAMS("programs"),
    DELOAD("deload"),
    POPULARITY("popularity"),
    BACKGROUND("background"),
}

data class RoadmapReference(
    val title: String,
    val url: String,
    val category: ReferenceCategory,
)

/** Sources behind the roadmap rules, grouped by category. */
object RoadmapReferences {
    val all: List<RoadmapReference> = listOf(
        // Programs
        RoadmapReference("StrongLifts · 5×5 Workout Program: Quick Start Guide", "https://stronglifts.com/stronglifts-5x5/workout-program", ReferenceCategory.PROGRAMS),
        RoadmapReference("StrongLifts · How to Progress on StrongLifts 5×5", "https://stronglifts.com/stronglifts-5x5/progress", ReferenceCategory.PROGRAMS),
        RoadmapReference("StrongLifts · How to Overcome Failure", "https://stronglifts.com/stronglifts-5x5/failure", ReferenceCategory.PROGRAMS),
        RoadmapReference("StrongLifts Support · How do I change my increments and deload settings?", "https://support.stronglifts.com/article/71-increments", ReferenceCategory.PROGRAMS),
        RoadmapReference("Madcow 5×5 · Bill Starr 5x5: Linear Version for Intermediate Lifters", "http://violentzen.com/MadCow/5x5_Program/Linear_5x5.htm", ReferenceCategory.PROGRAMS),
        RoadmapReference("StrongLifts · Madcow 5×5 Workout Guide", "https://stronglifts.com/madcow-5x5/workout-guide", ReferenceCategory.PROGRAMS),
        RoadmapReference("Lift5x5 · Madcow 5x5 program", "https://lift5x5.app/programs/madcow-5x5", ReferenceCategory.PROGRAMS),
        RoadmapReference("Lift5x5 · Texas Method", "https://lift5x5.app/programs/texas-method", ReferenceCategory.PROGRAMS),
        RoadmapReference("RPE Training · Texas Method Calculator", "https://rpetraining.com/texas-method", ReferenceCategory.PROGRAMS),
        RoadmapReference("Jim Wendler · 5/3/1: How to Build Pure Strength", "https://t-nation.com/t/5-3-1-how-to-build-pure-strength/281694", ReferenceCategory.PROGRAMS),
        RoadmapReference("Lift5x5 · When to stop 5x5 and switch programs", "https://lift5x5.app/blog/when-to-stop-5x5", ReferenceCategory.PROGRAMS),
        // Deloading
        RoadmapReference("Sports Medicine - Open · Integrating Deloading into Strength and Physique Sports Training Programmes (2023)", "https://sportsmedicine-open.springeropen.com/articles/10.1186/s40798-023-00633-0", ReferenceCategory.DELOAD),
        RoadmapReference("NSCA Strength and Conditioning Journal · A Practical Approach to Deloading (2025)", "https://journals.lww.com/nsca-scj/abstract/9900/a_practical_approach_to_deloading__recommendations.203.aspx", ReferenceCategory.DELOAD),
        RoadmapReference("Sports Medicine - Open · Deloading Practices in Strength and Physique Sports (2024)", "https://sportsmedicine-open.springeropen.com/articles/10.1186/s40798-024-00691-y", ReferenceCategory.DELOAD),
        RoadmapReference("Frontiers in Sports and Active Living · Coaches' perceptions, practices and experiences of deloading (2022)", "https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2022.1073223/full", ReferenceCategory.DELOAD),
        RoadmapReference("Cleveland Clinic · Why You Should Have a Deload Week (2024)", "https://health.clevelandclinic.org/deload-week", ReferenceCategory.DELOAD),
        RoadmapReference("PeerJ · Gaining more from doing less? A one-week deload period (2024)", "https://peerj.com/articles/16777", ReferenceCategory.DELOAD),
        // Popularity and comparison
        RoadmapReference("EliteFTS · 20 Most Popular Training Methods of 2015", "https://elitefts.com/blogs/training/20-most-popular-training-methods-of-2015", ReferenceCategory.POPULARITY),
        RoadmapReference("Lift Vault · Most Popular Lifting Programs (2019)", "https://liftvault.com/programs/popular-programs-2019", ReferenceCategory.POPULARITY),
        RoadmapReference("Outlift · The Most Popular Forms of Exercise (2020)", "https://outlift.com/most-popular-exercise-routines/", ReferenceCategory.POPULARITY),
        RoadmapReference("BarBend · Jim Wendler's 5/3/1 Vs. StrongLifts 5x5 Vs. Starting Strength", "https://barbend.com/5-3-1-vs-stronglifts-vs-starting-strength", ReferenceCategory.POPULARITY),
        RoadmapReference("Lift5x5 · Texas Method vs 5/3/1: which intermediate program?", "https://lift5x5.app/blog/texas-method-vs-531", ReferenceCategory.POPULARITY),
        RoadmapReference("Jim Wendler · 5/3/1 Named Most Popular Strength Training Program (2015)", "https://www.jimwendler.com/blogs/jimwendler-com/101084934-5-3-1-tops-the-list-most-popular-programs", ReferenceCategory.POPULARITY),
        RoadmapReference("Reddit r/effectivefitness · Most popular workout programs people are running in 2026", "https://www.reddit.com/r/effectivefitness/comments/1tilam5/most_popular_workout_programs_people_are_running", ReferenceCategory.POPULARITY),
        // Background
        RoadmapReference("Iron Coaching · 5x5 program variants overview", "https://ironcoaching.app/blog/5x5-workout-program", ReferenceCategory.BACKGROUND),
        RoadmapReference("Optimum Sports Performance · Bill Starr and the 5×5 training template", "http://optimumsportsperformance.com/blog/bill-starr-and-the-5x5-training-template", ReferenceCategory.BACKGROUND),
        RoadmapReference("Easyreps · After 5×5: Texas Method vs Madcow vs 5/3/1", "https://easyreps.app/blog-posts/after-5x5-intermediate-programs-texas-method-madcow", ReferenceCategory.BACKGROUND),
        RoadmapReference("StrongLifts · Madcow FAQ", "https://stronglifts.com/madcow-5x5/faq", ReferenceCategory.BACKGROUND),
        RoadmapReference("ACSM · Progression Models in Resistance Training for Healthy Adults (2009)", "https://journals.lww.com/acsm-msse/Fulltext/2009/03000/Progression_Models_in_Resistance_Training_for.26.aspx", ReferenceCategory.BACKGROUND),
    )
}

@Composable
fun RoadmapReferencesView(
    strings: AppStrings,
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            TextButton(onClick = onBack, modifier = Modifier.padding(top = 4.dp)) {
                Text(strings["common.back"])
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = strings["roadmap.references_title"],
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings["roadmap.references_intro"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ReferenceCategory.entries.forEach { category ->
                    val items = RoadmapReferences.all.filter { it.category == category }
                    if (items.isEmpty()) return@forEach
                    Text(
                        text = strings["roadmap.references_${category.key}"],
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column {
                            items.forEach { reference ->
                                Text(
                                    text = reference.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { uriHandler.openUri(reference.url) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
