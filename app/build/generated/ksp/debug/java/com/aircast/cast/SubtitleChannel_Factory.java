package com.aircast.cast;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class SubtitleChannel_Factory implements Factory<SubtitleChannel> {
  @Override
  public SubtitleChannel get() {
    return newInstance();
  }

  public static SubtitleChannel_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static SubtitleChannel newInstance() {
    return new SubtitleChannel();
  }

  private static final class InstanceHolder {
    static final SubtitleChannel_Factory INSTANCE = new SubtitleChannel_Factory();
  }
}
