package se.cloudshop.accounting;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AccountSeeder implements CommandLineRunner {

  private final AccountRepository accountRepository;

  public AccountSeeder(AccountRepository accountRepository) {
    this.accountRepository = accountRepository;
  }

  @Override
  @Transactional
  public void run(String... args) {
    upsert("1930", "Foretagskonto", "BOTH");
    upsert("1630", "Skattekonto", "BOTH");
    upsert("1580", "Fordran hos Stripe", "BOTH");
    upsert("1510", "Kundfordringar", "BOTH");
    upsert("1650", "Momsfordran", "BOTH");
    upsert("1220", "Inventarier och verktyg", "BOTH");
    upsert("1229", "Ackumulerade avskrivningar pa inventarier", "BOTH");
    upsert("2611", "Utgaende moms", "BOTH");
    upsert("2621", "Utgaende moms 12 procent", "BOTH");
    upsert("2631", "Utgaende moms 6 procent", "BOTH");
    upsert("2641", "Ingaende moms", "BOTH");
    upsert("2650", "Redovisningskonto for moms", "BOTH");
    upsert("3041", "Forsaljning tjanster 25 procent", "BOTH");
    upsert("3042", "Forsaljning tjanster 12 procent", "BOTH");
    upsert("3043", "Forsaljning tjanster 6 procent", "BOTH");
    // Ore rounding of the VAT settlement. Account to be confirmed by the accountant (ore plan, step 3).
    upsert("3740", "Oresutjamning", "BOTH");
    upsert("4010", "Inkop", "BOTH");
    upsert("5410", "Forbrukningsinventarier", "BOTH");
    upsert("5420", "Programvaror", "BOTH");
    upsert("5800", "Resekostnader", "BOTH");
    upsert("6570", "Bankkostnader", "BOTH");
    upsert("7010", "Lon till anstallda", "BOTH");
    upsert("7210", "Lon till tjansteman", "BOTH");
    upsert("7510", "Arbetsgivaravgifter", "BOTH");
    upsert("7830", "Avskrivningar pa maskiner och inventarier", "BOTH");
    upsert("1710", "Forutbetalda hyreskostnader", "BOTH");
    upsert("1790", "Ovriga forutbetalda kostnader och upplupna intakter", "BOTH");
    upsert("2990", "Ovriga upplupna kostnader och forutbetalda intakter", "BOTH");
    upsert("8999", "Arets resultat", "BOTH");

    upsert("2010", "Eget kapital", "SOLE_TRADER");
    upsert("2012", "Avrakning skatter och avgifter", "SOLE_TRADER");
    upsert("2013", "Egna uttag", "SOLE_TRADER");
    upsert("2018", "Egna insattningar", "SOLE_TRADER");
    upsert("2019", "Arets resultat", "SOLE_TRADER");

    upsert("2081", "Aktiekapital", "LIMITED_COMPANY");
    upsert("2091", "Balanserad vinst eller forlust", "LIMITED_COMPANY");
    upsert("2099", "Arets resultat", "LIMITED_COMPANY");
    upsert("2440", "Leverantorsskulder", "BOTH");
    upsert("2890", "Kortskuld och kortclearing", "BOTH");
    upsert("2510", "Skatteskulder", "LIMITED_COMPANY");
    upsert("2710", "Personalskatt", "LIMITED_COMPANY");
    upsert("2731", "Avrakning sociala avgifter", "LIMITED_COMPANY");
  }

  private void upsert(String number, String name, String companyType) {
    if (accountRepository.findByNumber(number).isEmpty()) {
      accountRepository.save(new Account(number, name, companyType));
    }
  }
}
