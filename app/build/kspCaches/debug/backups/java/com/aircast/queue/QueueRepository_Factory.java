package com.aircast.queue;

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
public final class QueueRepository_Factory implements Factory<QueueRepository> {
  @Override
  public QueueRepository get() {
    return newInstance();
  }

  public static QueueRepository_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static QueueRepository newInstance() {
    return new QueueRepository();
  }

  private static final class InstanceHolder {
    static final QueueRepository_Factory INSTANCE = new QueueRepository_Factory();
  }
}
