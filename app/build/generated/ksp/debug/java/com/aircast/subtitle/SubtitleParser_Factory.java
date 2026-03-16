package com.aircast.subtitle;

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
public final class SubtitleParser_Factory implements Factory<SubtitleParser> {
  @Override
  public SubtitleParser get() {
    return newInstance();
  }

  public static SubtitleParser_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static SubtitleParser newInstance() {
    return new SubtitleParser();
  }

  private static final class InstanceHolder {
    static final SubtitleParser_Factory INSTANCE = new SubtitleParser_Factory();
  }
}
