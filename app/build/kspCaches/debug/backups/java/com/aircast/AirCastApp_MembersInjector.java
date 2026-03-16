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
public final class AirCastApp_MembersInjector implements MembersInjector<AirCastApp> {
  private final Provider<BillingRepository> billingRepositoryProvider;

  public AirCastApp_MembersInjector(Provider<BillingRepository> billingRepositoryProvider) {
    this.billingRepositoryProvider = billingRepositoryProvider;
  }

  public static MembersInjector<AirCastApp> create(
      Provider<BillingRepository> billingRepositoryProvider) {
    return new AirCastApp_MembersInjector(billingRepositoryProvider);
  }

  @Override
  public void injectMembers(AirCastApp instance) {
    injectBillingRepository(instance, billingRepositoryProvider.get());
  }

  @InjectedFieldSignature("com.aircast.AirCastApp.billingRepository")
  public static void injectBillingRepository(AirCastApp instance,
      BillingRepository billingRepository) {
    instance.billingRepository = billingRepository;
  }
}
