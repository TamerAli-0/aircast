package com.aircast;

import com.aircast.billing.BillingRepository;
import dagger.MembersInjector;
import dagger.internal.DaggerGenerated;
import dagger.internal.InjectedFieldSignature;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import javax.annotation.processing.Generated;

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
public final class MainActivity_MembersInjector implements MembersInjector<MainActivity> {
  private final Provider<BillingRepository> billingRepositoryProvider;

  public MainActivity_MembersInjector(Provider<BillingRepository> billingRepositoryProvider) {
    this.billingRepositoryProvider = billingRepositoryProvider;
  }

  public static MembersInjector<MainActivity> create(
      Provider<BillingRepository> billingRepositoryProvider) {
    return new MainActivity_MembersInjector(billingRepositoryProvider);
  }

  @Override
  public void injectMembers(MainActivity instance) {
    injectBillingRepository(instance, billingRepositoryProvider.get());
  }

  @InjectedFieldSignature("com.aircast.MainActivity.billingRepository")
  public static void injectBillingRepository(MainActivity instance,
      BillingRepository billingRepository) {
    instance.billingRepository = billingRepository;
  }
}
