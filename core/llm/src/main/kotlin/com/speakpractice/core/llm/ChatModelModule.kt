package com.speakpractice.core.llm

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ChatModelModule {
    @Binds
    abstract fun bindChatModel(impl: LiteRtLmChatModel): ChatModel
}
