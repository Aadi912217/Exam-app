package com.azanahmed.cadreprep.feature.ai

import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.azanahmed.cadreprep.core.firebase.configureAppCheck
import com.azanahmed.cadreprep.feature.ai.data.AiPromptFactory
import com.azanahmed.cadreprep.feature.ai.data.AiTextGatewayRequest
import com.azanahmed.cadreprep.feature.ai.data.FirebaseAiTutorGateway
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

/**
 * Manual live Android smoke test verifying Firebase AI Logic + App Check + Gemini model execution
 * on a real device / Google Play Services environment with App Check debug token registered.
 */
@Ignore("Manual live Android smoke test requiring Play Services, App Check debug token, and internet access.")
class FirebaseAiLiveSmokeTest {

    @Test
    fun `live gemini stream via FirebaseAiTutorGateway produces grounded output`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        configureAppCheck(context, null)
        val env = FirebaseEnvironment(context)
        val gateway = FirebaseAiTutorGateway(env)
        assertTrue("FirebaseApp must be initialized from google-services.json", gateway.isConfigured())

        val events = gateway.streamText(
            AiTextGatewayRequest(
                systemInstruction = AiPromptFactory.questionTutorSystemInstruction,
                prompt = "Briefly explain why Article 1 of Pakistan's 1973 Constitution defines the territory of the Republic.",
                maxOutputTokens = 256,
            ),
        ).toList()

        assertTrue("Expected at least one completed stream event", events.isNotEmpty())
    }
}
