package com.speakpractice.feature.live

import androidx.annotation.DrawableRes
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.model.VoiceGender

/**
 * Someone to talk to in live practice. [role] and [topic] go into the model's instructions;
 * [opener] is the first thing they say when the call connects.
 */
data class Partner(
    val id: String,
    val name: String,
    val title: String,
    val description: String,
    val voice: VoiceGender,
    @DrawableRes val icon: Int,
    val opener: String,
    val role: String? = null,
    val topic: String? = null,
    /** Id of this partner's own Piper voice in models.json; used when downloaded. */
    val voiceId: String? = null,
) {
    val label: String get() = "$name · $title"
}

object Partners {
    val all: List<Partner> = listOf(
        Partner(
            id = "free",
            name = "Asha",
            voiceId = "piper-kristin",
            title = "Friend",
            description = "Talk about anything you like",
            voice = VoiceGender.FEMALE,
            icon = DesignR.drawable.ic_chat,
            opener = "Hi! It's Asha. So nice to hear from you. What would you like to talk about today?",
            role = "a warm, cheerful friend",
        ),
        Partner(
            id = "my-day",
            name = "Rohan",
            voiceId = "piper-bryce",
            title = "Friend",
            description = "Tell him about your day",
            voice = VoiceGender.MALE,
            icon = DesignR.drawable.ic_streak,
            opener = "Hey, it's Rohan! How was your day? Tell me everything.",
            role = "a relaxed, curious friend",
            topic = "the learner's day, work or studies, and plans for tomorrow",
        ),
        Partner(
            id = "interview",
            name = "Ms Kapoor",
            voiceId = "piper-cori",
            title = "Interviewer",
            description = "Practise a job interview",
            voice = VoiceGender.FEMALE,
            icon = DesignR.drawable.ic_scenario,
            opener = "Good morning, and thank you for coming in. Shall we begin? Please tell me a little about yourself.",
            role = "a polite, encouraging HR interviewer at an Indian company. Ask one common interview question at a time",
        ),
        Partner(
            id = "shop",
            name = "Ramesh",
            voiceId = "piper-joe",
            title = "Shopkeeper",
            description = "Buy things and bargain at a market",
            voice = VoiceGender.MALE,
            icon = DesignR.drawable.ic_search,
            opener = "Namaste! Welcome to my shop. What are you looking for today?",
            role = "a friendly shopkeeper in an Indian market who likes to bargain politely",
        ),
        Partner(
            id = "food",
            name = "Priya",
            voiceId = "piper-ljspeech",
            title = "Food lover",
            description = "Talk about food, cooking and restaurants",
            voice = VoiceGender.FEMALE,
            icon = DesignR.drawable.ic_play,
            opener = "Hi, I'm Priya, and I love food! What did you eat today?",
            role = "a food lover",
            topic = "favourite dishes, home cooking, street food and restaurants in India",
        ),
        Partner(
            id = "travel",
            name = "Vikram",
            voiceId = "piper-john",
            title = "Travel guide",
            description = "Plan a trip and ask for directions",
            voice = VoiceGender.MALE,
            icon = DesignR.drawable.ic_home,
            opener = "Hello! I'm Vikram, your travel guide. Where would you like to go?",
            role = "a helpful travel guide",
            topic = "planning a trip in India: places, trains, hotels and directions",
        ),
        Partner(
            id = "doctor",
            name = "Dr Iyer",
            voiceId = "piper-alba-female",
            title = "Doctor",
            description = "Describe how you feel to a doctor",
            voice = VoiceGender.FEMALE,
            icon = DesignR.drawable.ic_check,
            opener = "Hello, please have a seat. What brings you here today?",
            role = "a kind family doctor. Ask simple questions about symptoms. " +
                "Never give real medical advice; keep it a practice role-play",
        ),
        Partner(
            id = "colleague",
            name = "Neha",
            voiceId = "piper-vctk-p239",
            title = "Colleague",
            description = "Small talk at the office",
            voice = VoiceGender.FEMALE,
            icon = DesignR.drawable.ic_models,
            opener = "Hi! Good to see you. How's work going this week?",
            role = "a friendly office colleague making small talk over tea",
        ),
        Partner(
            id = "customer-care",
            name = "Arjun",
            voiceId = "piper-norman",
            title = "Customer care",
            description = "Call about a problem with an order",
            voice = VoiceGender.MALE,
            icon = DesignR.drawable.ic_call,
            opener = "Thank you for calling. My name is Arjun. How may I help you today?",
            role = "a patient customer care agent for an online shop, helping with a late or wrong order",
        ),
    )

    /** A partner for a topic the learner typed themselves. */
    fun custom(topic: String): Partner = all.first().copy(
        id = CUSTOM_ID,
        title = "Your topic",
        description = topic,
        opener = "Hi! It's Asha. I hear you want to talk about $topic. Let's start! What do you think about it?",
        topic = topic,
    )

    fun byId(id: String, customTopic: String?): Partner =
        if (id == CUSTOM_ID && !customTopic.isNullOrBlank()) custom(customTopic) else all.firstOrNull { it.id == id } ?: all.first()

    const val CUSTOM_ID = "custom"
}
