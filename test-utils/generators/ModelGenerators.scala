/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package generators

import config.Constants.fixedEstablishmentTradingNameMaxLength
import models.*
import models.amend.PreviousRegistration
import models.checkVatDetails.CheckVatDetails
import models.core.{Match, TraderId}
import models.domain.ModelHelpers.normaliseSpaces
import models.domain.VatCustomerInfo
import models.enrolments.{EACDEnrolment, EACDEnrolments, EACDIdentifiers}
import models.etmp.*
import models.etmp.amend.{AmendRegistrationResponse, EtmpAmendRegistrationChangeLog, EtmpExclusionDetails}
import models.etmp.display.{EtmpDisplayEuRegistrationDetails, EtmpDisplayRegistration, EtmpDisplaySchemeDetails, RegistrationWrapper}
import models.euDetails.{EuDetails, RegistrationType}
import models.iossRegistration.*
import models.ossExclusions.ExclusionReason
import models.ossRegistration.*
import models.previousIntermediaryRegistrations.{IntermediaryIdentificationNumberValidation, NonCompliantDetails, PreviousIntermediaryRegistrationDetails, PreviousIntermediaryRegistrationDetailsWithOptionalIntermediaryNumber}
import models.requests.SaveForLaterRequest
import models.returns.*
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.Gen.{choose, listOfN, option}
import org.scalacheck.{Arbitrary, Gen}
import play.api.libs.json.{JsObject, Json}
import uk.gov.hmrc.domain.Vrn

import java.time.temporal.ChronoUnit
import java.time.{Instant, LocalDate, LocalDateTime, Month, ZoneOffset}

trait ModelGenerators extends EtmpModelGenerators {

  def localDateTimeGen(
                        min: LocalDateTime = LocalDateTime.of(2022, 1, 1, 0, 0),
                        max: LocalDateTime = LocalDateTime.now(ZoneOffset.UTC)
                      ): Gen[LocalDateTime] = {
    val minEpoch = min.toEpochSecond(ZoneOffset.UTC)
    val maxEpoch = max.toEpochSecond(ZoneOffset.UTC)

    Gen.choose(minEpoch, maxEpoch)
      .map(epoch => LocalDateTime.ofEpochSecond(epoch, 0, ZoneOffset.UTC))
  }

  implicit lazy val arbitraryContinueRegistration: Arbitrary[ContinueRegistration] =
    Arbitrary {
      Gen.oneOf(ContinueRegistration.values.toSeq)
    }

  private val maxFieldLength: Int = 35
  private val maxEuTaxReferenceLength: Int = 20
  private val intermediaryNumberFixedLength: Int = 7

  implicit lazy val arbitraryContactDetails: Arbitrary[ContactDetails] = {
    Arbitrary {
      for {
        fullName <- arbitrary[String]
        telephoneNumber <- arbitrary[String]
        emailAddress <- arbitrary[String]
      } yield ContactDetails(fullName, telephoneNumber, emailAddress)
    }
  }

  implicit lazy val arbitraryCheckVatDetails: Arbitrary[CheckVatDetails] = {
    Arbitrary {
      Gen.oneOf(CheckVatDetails.values)
    }
  }

  private def commonFieldString(maxLength: Int): Gen[String] = (for {
    length <- choose(1, maxLength)
    chars <- listOfN(length, commonFieldSafeInputs)
  } yield chars.mkString).retryUntil(_.trim.nonEmpty)

  private def commonFieldSafeInputs: Gen[Char] = Gen.oneOf(
    Gen.alphaNumChar,
    Gen.oneOf('À' to 'ÿ'),
    Gen.const('.'),
    Gen.const(','),
    Gen.const('/'),
    Gen.const('’'),
    Gen.const('\''),
    Gen.const('"'),
    Gen.const('_'),
    Gen.const('&'),
    Gen.const(' '),
    Gen.const('\'')
  )

  def datesBetween(min: LocalDate, max: LocalDate): Gen[LocalDate] = {

    def toMillis(date: LocalDate): Long = {
      date.atStartOfDay.atZone(ZoneOffset.UTC).toInstant.toEpochMilli
    }

    Gen.choose(toMillis(min), toMillis(max)).map {
      millis =>
        Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate
    }
  }

  implicit lazy val arbitraryDate: Arbitrary[LocalDate] = {
    Arbitrary {
      datesBetween(LocalDate.of(2021, 7, 1), LocalDate.of(2023, 12, 31))
    }
  }

  implicit lazy val arbitraryDesAddress: Arbitrary[DesAddress] = {
    Arbitrary {
      for {
        line1 <- commonFieldString(maxFieldLength)
        line2 <- Gen.option(commonFieldString(maxFieldLength))
        line3 <- Gen.option(commonFieldString(maxFieldLength))
        line4 <- Gen.option(commonFieldString(maxFieldLength))
        line5 <- Gen.option(commonFieldString(maxFieldLength))
        postCode <- Gen.option(arbitrary[String])
        country <- Gen.oneOf(Country.internationalCountries.map(_.code))
      } yield DesAddress(
        normaliseSpaces(line1),
        normaliseSpaces(line2),
        normaliseSpaces(line3),
        normaliseSpaces(line4),
        normaliseSpaces(line5),
        normaliseSpaces(postCode),
        country
      )
    }
  }

  implicit lazy val arbitraryInternationalAddress: Arbitrary[InternationalAddress] = {
    Arbitrary {
      for {
        line1 <- commonFieldString(maxFieldLength)
        line2 <- Gen.option(commonFieldString(maxFieldLength))
        townOrCity <- commonFieldString(maxFieldLength)
        stateOrRegion <- Gen.option(commonFieldString(maxFieldLength))
        postCode <- Gen.option(arbitrary[String])
        country <- Gen.oneOf(Country.internationalCountries)
      } yield InternationalAddress(
        normaliseSpaces(line1),
        normaliseSpaces(line2),
        normaliseSpaces(townOrCity),
        normaliseSpaces(stateOrRegion),
        normaliseSpaces(postCode),
        country
      )
    }
  }

  implicit lazy val arbitraryInternationalAddressWithTradingName: Arbitrary[InternationalAddressWithTradingName] = {
    Arbitrary {
      for {
        tradingName <- commonFieldString(maxFieldLength)
        line1 <- commonFieldString(maxFieldLength)
        line2 <- Gen.option(commonFieldString(maxFieldLength))
        townOrCity <- commonFieldString(maxFieldLength)
        stateOrRegion <- Gen.option(commonFieldString(maxFieldLength))
        postCode <- Gen.option(arbitrary[String])
        country <- Gen.oneOf(Country.internationalCountries)
      } yield InternationalAddressWithTradingName(
        normaliseSpaces(tradingName),
        normaliseSpaces(line1),
        normaliseSpaces(line2),
        normaliseSpaces(townOrCity),
        normaliseSpaces(stateOrRegion),
        normaliseSpaces(postCode),
        country
      )
    }
  }

  implicit lazy val arbitraryUkAddress: Arbitrary[UkAddress] = {
    Arbitrary {
      for {
        line1 <- commonFieldString(maxFieldLength)
        line2 <- commonFieldString(maxFieldLength)
        townOrCity <- commonFieldString(maxFieldLength)
        county <- commonFieldString(maxFieldLength)
        postCode <- arbitrary[String]
      } yield UkAddress(
        line1 = normaliseSpaces(line1),
        line2 = Some(normaliseSpaces(line2)),
        townOrCity = normaliseSpaces(townOrCity),
        county = Some(normaliseSpaces(county)),
        postCode = normaliseSpaces(postCode)
      )
    }
  }

  implicit lazy val arbitraryBic: Arbitrary[Bic] = {
    val asciiCodeForA = 65
    val asciiCodeForN = 78
    val asciiCodeForP = 80
    val asciiCodeForZ = 90

    Arbitrary {
      for {
        firstChars <- Gen.listOfN(6, Gen.alphaUpperChar).map(_.mkString)
        char7 <- Gen.oneOf(Gen.alphaUpperChar, Gen.choose(2, 9).map(_.toString.head))
        char8 <- Gen.oneOf(
          Gen.choose(asciiCodeForA, asciiCodeForN).map(_.toChar),
          Gen.choose(asciiCodeForP, asciiCodeForZ).map(_.toChar),
          Gen.choose(0, 9).map(_.toString.head)
        )
        lastChars <- Gen.option(Gen.listOfN(3, Gen.oneOf(Gen.alphaUpperChar, Gen.numChar)).map(_.mkString))
      } yield Bic(s"$firstChars$char7$char8${lastChars.getOrElse("")}").get
    }
  }
  implicit lazy val arbitraryIban: Arbitrary[Iban] = {
    Arbitrary {
      Gen.oneOf(
        "GB94BARC10201530093459",
        "GB33BUKB20201555555555",
        "DE29100100100987654321",
        "GB24BKEN10000031510604",
        "GB27BOFI90212729823529",
        "GB17BOFS80055100813796",
        "GB92BARC20005275849855",
        "GB66CITI18500812098709",
        "GB15CLYD82663220400952",
        "GB26MIDL40051512345674",
        "GB76LOYD30949301273801",
        "GB25NWBK60080600724890",
        "GB60NAIA07011610909132",
        "GB29RBOS83040210126939",
        "GB79ABBY09012603367219",
        "GB21SCBL60910417068859",
        "GB42CPBK08005470328725"
      ).map(v => Iban(v).toOption.get)
    }
  }

  implicit lazy val arbitraryVrn: Arbitrary[Vrn] = {
    Arbitrary {
      for {
        chars <- Gen.listOfN(9, Gen.numChar)
      } yield Vrn(chars.mkString(""))
    }
  }

  implicit val arbitraryAddress: Arbitrary[Address] = {
    Arbitrary {
      Gen.oneOf(
        arbitrary[InternationalAddress],
        arbitrary[DesAddress]
      )
    }
  }

  implicit lazy val arbitraryCountry: Arbitrary[Country] = {
    Arbitrary {
      Gen.oneOf(Country.euCountries)
    }
  }

  implicit lazy val arbitraryOssBusinessContactDetails: Arbitrary[OssContactDetails] = {
    Arbitrary {
      for {
        fullName <- arbitrary[String]
        telephoneNumber <- arbitrary[String]
        emailAddress <- arbitrary[String]
      } yield OssContactDetails(fullName, telephoneNumber, emailAddress)
    }
  }

  implicit lazy val arbitraryBankDetails: Arbitrary[BankDetails] = {
    Arbitrary {
      for {
        accountName <- arbitrary[String]
        bic <- Gen.option(arbitrary[Bic])
        iban <- arbitrary[Iban]
      } yield BankDetails(accountName, bic, iban)
    }
  }

  implicit lazy val arbitraryAdminUse: Arbitrary[OssAdminUse] = {
    Arbitrary {
      for {
        changeDate <- arbitrary[LocalDateTime]
      } yield OssAdminUse(Some(changeDate))
    }
  }

  implicit lazy val arbitraryTradingName: Arbitrary[TradingName] = {
    Arbitrary {
      for {
        name <- commonFieldString(maxFieldLength)
      } yield {
        TradingName(name)
      }
    }
  }

  implicit lazy val arbitraryOssVatDetails: Arbitrary[OssVatDetails] = {
    Arbitrary {
      for {
        registrationDate <- arbitrary[Int].map(n => LocalDate.ofEpochDay(n))
        address <- arbitrary[Address]
        partOfVatGroup <- arbitrary[Boolean]
        source <- arbitrary[OssVatDetailSource]
      } yield OssVatDetails(registrationDate, address, partOfVatGroup, source)
    }
  }

  implicit val arbitraryOssVatDetailSource: Arbitrary[OssVatDetailSource] = {
    Arbitrary(
      Gen.oneOf(OssVatDetailSource.values)
    )
  }

  implicit val arbitraryOssRegistration: Arbitrary[OssRegistration] = {
    Arbitrary {
      for {
        vrn <- arbitraryVrn.arbitrary
        name <- arbitrary[String]
        vatDetails <- arbitrary[OssVatDetails]
        contactDetails <- arbitrary[OssContactDetails]
        bankDetails <- arbitrary[BankDetails]
        commencementDate <- datesBetween(LocalDate.of(2021, 7, 1), LocalDate.now)
        isOnlineMarketplace <- arbitrary[Boolean]
        adminUse <- arbitrary[OssAdminUse]
      } yield {
        OssRegistration(
          vrn = vrn,
          registeredCompanyName = name,
          tradingNames = Seq.empty,
          vatDetails = vatDetails,
          euRegistrations = Seq.empty,
          contactDetails: OssContactDetails,
          websites = Seq.empty,
          commencementDate = commencementDate,
          previousRegistrations = Seq.empty,
          bankDetails = bankDetails,
          isOnlineMarketplace = isOnlineMarketplace,
          niPresence = None,
          dateOfFirstSale = None,
          submissionReceived = None,
          lastUpdated = None,
          adminUse = adminUse
        )
      }
    }
  }

  implicit lazy val arbitraryEACDIdentifiers: Arbitrary[EACDIdentifiers] = {
    Arbitrary {
      for {
        key <- Gen.alphaStr
        value <- Gen.alphaStr
      } yield EACDIdentifiers(
        key = key,
        value = value
      )
    }
  }

  implicit lazy val arbitraryEACDEnrolment: Arbitrary[EACDEnrolment] = {
    Arbitrary {
      for {
        service <- Gen.alphaStr
        state <- Gen.alphaStr
        dateRecently <- localDateTimeGen()
        identifiers <- Gen.listOfN(3, arbitraryEACDIdentifiers.arbitrary)
      } yield EACDEnrolment(
        service = service,
        state = state,
        activationDate = Some(dateRecently.truncatedTo(ChronoUnit.MILLIS)),
        identifiers = identifiers
      )
    }
  }

  implicit lazy val arbitraryEACDEnrolments: Arbitrary[EACDEnrolments] = {
    Arbitrary {
      for {
        enrolments <- Gen.listOfN(3, arbitraryEACDEnrolment.arbitrary)
      } yield EACDEnrolments(
        enrolments = enrolments
      )
    }
  }

  implicit val arbitraryIossEtmpExclusion: Arbitrary[IossEtmpExclusion] = {
    Arbitrary {
      for {
        exclusionReason <- Gen.oneOf(IossEtmpExclusionReason.values)
        effectiveDate <- datesBetween(LocalDate.of(2021, 7, 1), LocalDate.of(2022, 12, 31))
        decisionDate <- datesBetween(LocalDate.of(2021, 7, 1), LocalDate.of(2022, 12, 31))
        quarantine <- arbitrary[Boolean]
      } yield IossEtmpExclusion(
        exclusionReason = exclusionReason,
        effectiveDate = effectiveDate,
        decisionDate = decisionDate,
        quarantine = quarantine
      )
    }
  }

  implicit lazy val arbitraryIossEtmpTradingName: Arbitrary[IossEtmpTradingName] = {
    Arbitrary {
      for {
        tradingName <- Gen.alphaStr
      } yield IossEtmpTradingName(tradingName)
    }
  }

  implicit lazy val arbitraryIossEtmpBankDetails: Arbitrary[IossEtmpBankDetails] = {
    Arbitrary {
      for {
        accountName <- Gen.alphaStr
        bic <- Gen.option(arbitrary[Bic])
        iban <- arbitrary[Iban]
      } yield IossEtmpBankDetails(accountName, bic, iban)
    }
  }


  implicit lazy val arbitraryIossEtmpDisplaySchemeDetails: Arbitrary[IossEtmpDisplaySchemeDetails] = {
    Arbitrary {
      for {
        contactName <- Gen.alphaStr
        businessTelephoneNumber <- Gen.alphaStr
        businessEmailId <- Gen.alphaStr
      } yield IossEtmpDisplaySchemeDetails(
        contactName = contactName,
        businessTelephoneNumber = businessTelephoneNumber,
        businessEmailId = businessEmailId
      )
    }
  }

  implicit lazy val arbitraryIossEtmpDisplayRegistration: Arbitrary[IossEtmpDisplayRegistration] = {
    Arbitrary {
      for {
        tradingNames <- Gen.listOfN(3, arbitraryIossEtmpTradingName.arbitrary)
        schemeDetails <- arbitraryIossEtmpDisplaySchemeDetails.arbitrary
        bankDetails <- arbitraryIossEtmpBankDetails.arbitrary
        exclusions <- arbitraryIossEtmpExclusion.arbitrary
      } yield IossEtmpDisplayRegistration(
        tradingNames = tradingNames,
        schemeDetails = schemeDetails,
        bankDetails = bankDetails,
        exclusions = Seq(exclusions)
      )
    }
  }

  implicit lazy val arbitrarySalesChannels: Arbitrary[SalesChannels] = {
    Arbitrary {
      Gen.oneOf(SalesChannels.values)
    }
  }

  implicit lazy val arbitraryFixedEstablishment: Arbitrary[OssTradeDetails] = {
    Arbitrary {
      for {
        tradingName <- arbitrary[String]
        address <- arbitrary[InternationalAddress]
      } yield OssTradeDetails(tradingName, address)
    }
  }

  implicit val arbitraryEuTaxIdentifierType: Arbitrary[OssEuTaxIdentifierType] = {
    Arbitrary {
      Gen.oneOf(OssEuTaxIdentifierType.values)
    }
  }

  implicit val arbitraryEuTaxIdentifier: Arbitrary[OssEuTaxIdentifier] = {
    Arbitrary {
      for {
        identifierType <- arbitrary[OssEuTaxIdentifierType]
        value <- arbitrary[Int].map(_.toString)
      } yield OssEuTaxIdentifier(identifierType, value)
    }
  }

  implicit val arbitraryVatCustomerInfo: Arbitrary[VatCustomerInfo] = {
    Arbitrary {
      for {
        desAddress <- arbitraryDesAddress.arbitrary
        registrationDate <- arbitraryDate.arbitrary
        organisationName <- Gen.alphaStr
        individualName <- Gen.alphaStr
        singleMarketIndicator <- arbitrary[Boolean]
      } yield {
        VatCustomerInfo(
          desAddress = desAddress,
          registrationDate = registrationDate,
          organisationName = Some(organisationName),
          individualName = Some(individualName),
          singleMarketIndicator = singleMarketIndicator,
          deregistrationDecisionDate = None
        )
      }
    }
  }

  implicit lazy val arbitraryRegistrationType: Arbitrary[RegistrationType] = {
    Arbitrary {
      Gen.oneOf(RegistrationType.values)
    }
  }

  implicit lazy val genEuTaxReference: Gen[String] = {
    Gen.listOfN(maxEuTaxReferenceLength, Gen.alphaNumChar).map(_.mkString)
  }

  implicit lazy val arbitraryEuVatNumber: Gen[String] = {
    for {
      countryCode <- Gen.oneOf(Country.euCountries.map(_.code))
      matchedCountryRule = CountryWithValidationDetails.euCountriesWithVRNValidationRules.find(_.country.code == countryCode).head
    } yield s"$countryCode${matchedCountryRule.exampleVrn}"
  }

  implicit lazy val genFixedEstablishmentTradingName: Gen[String] = {
    Gen.alphaStr.retryUntil(s => s.length > 10 && s.length <= fixedEstablishmentTradingNameMaxLength)
  }

  implicit lazy val arbitraryEuDetails: Arbitrary[EuDetails] = {
    Arbitrary {
      for {
        hasFixedEstablishment <- arbitrary[Boolean]
        registrationType <- arbitraryRegistrationType.arbitrary
        euTaxReference <- genEuTaxReference
        fixedEstablishmentAddress <- arbitraryInternationalAddressWithTradingName.arbitrary
        euVatNumber = arbitraryEuVatNumber.sample.get
        countryCode = euVatNumber.substring(0, 2)
        euCountry = Country.euCountries.find(_.code == countryCode).head
      } yield EuDetails(
        euCountry = euCountry,
        hasFixedEstablishment = Some(hasFixedEstablishment),
        registrationType = Some(registrationType),
        euVatNumber = Some(euVatNumber),
        euTaxReference = Some(euTaxReference),
        fixedEstablishmentAddress = Some(fixedEstablishmentAddress)
      )
    }
  }

  implicit lazy val arbitraryIntermediaryNumberPrefix: Arbitrary[String] = {
    Arbitrary {
      for {
        countryCode <- Gen.oneOf(Country.euCountries.map(_.code))
        intermediaryCountryRule = IntermediaryIdentificationNumberValidation.euCountriesWithIntermediaryValidationRules
          .find(_.country.code == countryCode).head
      } yield s"${intermediaryCountryRule.vrnRegex.substring(1, 6)}"
    }
  }

  def numStringWithFixedLength(length: Int): Gen[String] = {
    (
      for {
        chars <- listOfN(length, Gen.numChar)
      } yield chars.mkString).suchThat(_.trim.nonEmpty)
  }

  implicit lazy val arbitraryNonCompliantDetails: Arbitrary[NonCompliantDetails] = {
    Arbitrary {
      for {
        nonCompliantReturns <- option(arbitrary[Int])
        nonCompliantPayments <- option(arbitrary[Int])
      } yield {
        NonCompliantDetails(
          nonCompliantReturns = nonCompliantReturns,
          nonCompliantPayments = nonCompliantPayments
        )
      }
    }
  }

  implicit lazy val arbitraryPreviousIntermediaryRegistrationDetails: Arbitrary[PreviousIntermediaryRegistrationDetails] = {
    Arbitrary {
      for {
        countryPrefix <- arbitraryIntermediaryNumberPrefix.arbitrary
        country = IntermediaryIdentificationNumberValidation.euCountriesWithIntermediaryValidationRules
          .find(_.vrnRegex.contains(countryPrefix)).map(_.country).head
        number <- numStringWithFixedLength(intermediaryNumberFixedLength)
        nonCompliantDetails <- arbitraryNonCompliantDetails.arbitrary
      } yield PreviousIntermediaryRegistrationDetails(
        previousEuCountry = country,
        previousIntermediaryNumber = s"$countryPrefix$number",
        nonCompliantDetails = Some(nonCompliantDetails)
      )
    }
  }

  implicit lazy val arbitraryPreviousIntermediaryRegistrationDetailsWithOptionalIntermediaryNumber:
    Arbitrary[PreviousIntermediaryRegistrationDetailsWithOptionalIntermediaryNumber] = {
    Arbitrary {
      for {
        countryPrefix <- arbitraryIntermediaryNumberPrefix.arbitrary
        country = IntermediaryIdentificationNumberValidation.euCountriesWithIntermediaryValidationRules
          .find(_.vrnRegex.contains(countryPrefix)).map(_.country).head
        number <- numStringWithFixedLength(intermediaryNumberFixedLength)
      } yield PreviousIntermediaryRegistrationDetailsWithOptionalIntermediaryNumber(
        previousEuCountry = country,
        previousIntermediaryNumber = Some(s"$countryPrefix$number")
      )
    }
  }

  implicit val arbitrarySavedUserAnswers: Arbitrary[SavedUserAnswers] = {
    Arbitrary {
      for {
        vrn <- arbitraryVrn.arbitrary
        data = JsObject(Seq("savedUserAnswers" -> Json.toJson("userAnswers")))
        now = Instant.now
      } yield SavedUserAnswers(vrn, data, None, now)
    }
  }

  implicit val arbitrarySaveForLaterRequest: Arbitrary[SaveForLaterRequest] = {
    Arbitrary {
      for {
        vrn <- arbitraryVrn.arbitrary
        data = Json.toJson("savedAnswers")
      } yield {
        SaveForLaterRequest(
          vrn = vrn,
          data = data,
          vatInfo = None
        )
      }
    }
  }

  implicit lazy val genIntermediaryNumber: Gen[String] = {
    for {
      intermediaryNumber <- Gen.listOfN(12, Gen.alphaChar).map(_.mkString)
    } yield intermediaryNumber
  }

  implicit lazy val arbitraryEtmpAdminUse: Arbitrary[EtmpAdminUse] = {
    Arbitrary {
      for {
        changeDate <- arbitrary[LocalDateTime]
      } yield EtmpAdminUse(changeDate = Some(changeDate))
    }
  }

  implicit lazy val arbitraryEtmpClientDetails: Arbitrary[EtmpClientDetails] = {
    Arbitrary {
      for {
        clientName <- Gen.alphaStr
        clientIossID <- Gen.alphaNumStr
        clientExcluded <- arbitrary[Boolean]
      } yield {
        EtmpClientDetails(
          clientName = clientName,
          clientIossID = clientIossID,
          clientExcluded = clientExcluded
        )
      }
    }
  }

  implicit lazy val arbitraryOtherIossIntermediaryRegistrations: Arbitrary[EtmpOtherIossIntermediaryRegistrations] = {
    Arbitrary {
      for {
        issuedBy <- arbitraryCountry.arbitrary.map(_.code)
        intermediaryNumber <- genIntermediaryNumber
      } yield {
        EtmpOtherIossIntermediaryRegistrations(
          issuedBy = issuedBy,
          intermediaryNumber = intermediaryNumber
        )
      }
    }
  }

  implicit lazy val arbitraryIntermediaryDetails: Arbitrary[EtmpIntermediaryDetails] = {
    Arbitrary {
      for {
        otherIossIntermediaryRegistrations <- Gen.listOfN(3, arbitraryOtherIossIntermediaryRegistrations.arbitrary)
      } yield {
        EtmpIntermediaryDetails(
          otherIossIntermediaryRegistrations = otherIossIntermediaryRegistrations
        )
      }
    }
  }
  // may be required for testing
  implicit lazy val arbitraryPreviousRegistration: Arbitrary[PreviousRegistration] = {
    Arbitrary {
      for {
        intermediaryNumber <- genIntermediaryNumber
        startPeriod <- Gen.choose(LocalDate.of(2020, 1, 1).toEpochDay, LocalDate.of(2025, 12, 31).toEpochDay)
          .map(LocalDate.ofEpochDay)
        endPeriod <- Gen.choose(startPeriod.toEpochDay, startPeriod.plusMonths(12).toEpochDay)
          .map(LocalDate.ofEpochDay)
      } yield PreviousRegistration(
        intermediaryNumber = intermediaryNumber,
        startPeriod = startPeriod,
        endPeriod = endPeriod
      )
    }
  }

  implicit lazy val arbitraryEtmpExclusion: Arbitrary[EtmpExclusion] = {
    Arbitrary {
      for {
        exclusionReason <- Gen.oneOf(EtmpExclusionReason.values)
        effectiveDate <- arbitrary[LocalDate]
        decisionDate <- arbitrary[LocalDate]
        quarantine <- arbitrary[Boolean]
      } yield {
        EtmpExclusion(
          exclusionReason = exclusionReason,
          effectiveDate = effectiveDate,
          decisionDate = decisionDate,
          quarantine = quarantine
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpDisplayEuRegistrationDetails: Arbitrary[EtmpDisplayEuRegistrationDetails] = {
    Arbitrary {
      for {
        issuedBy <- arbitraryCountry.arbitrary.map(_.code)
        vatNumber <- arbitraryEuVatNumber
        taxIdentificationNumber <- genEuTaxReference
        fixedEstablishmentTradingName <- arbitraryEtmpTradingName.arbitrary.map(_.tradingName)
        fixedEstablishmentAddressLine1 <- Gen.alphaStr
        fixedEstablishmentAddressLine2 <- Gen.alphaStr
        townOrCity <- Gen.alphaStr
        regionOrState <- Gen.alphaStr
        postcode <- Gen.alphaStr
      } yield {
        EtmpDisplayEuRegistrationDetails(
          issuedBy = issuedBy,
          vatNumber = Some(vatNumber),
          taxIdentificationNumber = Some(taxIdentificationNumber),
          fixedEstablishmentTradingName = fixedEstablishmentTradingName,
          fixedEstablishmentAddressLine1 = fixedEstablishmentAddressLine1,
          fixedEstablishmentAddressLine2 = Some(fixedEstablishmentAddressLine2),
          townOrCity = townOrCity,
          regionOrState = Some(regionOrState),
          postcode = Some(postcode)
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpPreviousEuRegistrationDetails: Arbitrary[EtmpPreviousEuRegistrationDetails] = {
    Arbitrary {
      for {
        issuedBy <- arbitraryCountry.arbitrary.map(_.code)
        registrationNumber <- arbitrary[String]
        schemeType <- Gen.oneOf(SchemeType.values)
        intermediaryNumber <- genIntermediaryNumber
      } yield {
        EtmpPreviousEuRegistrationDetails(
          issuedBy = issuedBy,
          registrationNumber = registrationNumber,
          schemeType = schemeType,
          intermediaryNumber = Some(intermediaryNumber)
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpDisplaySchemeDetails: Arbitrary[EtmpDisplaySchemeDetails] = {
    Arbitrary {
      for {
        commencementDate <- arbitrary[LocalDate].map(_.toString)
        euRegistrationDetails <- Gen.listOfN(3, arbitraryEtmpDisplayEuRegistrationDetails.arbitrary)
        contactName <- Gen.alphaStr
        businessTelephoneNumber <- Gen.alphaNumStr
        businessEmailId <- Gen.alphaStr
        unusableStatus <- arbitrary[Boolean]
        nonCompliant <- Gen.oneOf("1", "2")
      } yield {
        EtmpDisplaySchemeDetails(
          commencementDate = commencementDate,
          euRegistrationDetails = euRegistrationDetails,
          contactName = contactName,
          businessTelephoneNumber = businessTelephoneNumber,
          businessEmailId = businessEmailId,
          unusableStatus = unusableStatus,
          nonCompliantReturns = Some(nonCompliant),
          nonCompliantPayments = Some(nonCompliant)
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpBankDetails: Arbitrary[EtmpBankDetails] = {
    Arbitrary {
      for {
        accountName <- arbitrary[String]
        bic <- arbitraryBic.arbitrary
        iban <- arbitraryIban.arbitrary
      } yield {
        EtmpBankDetails(
          accountName = accountName,
          bic = Some(bic),
          iban = iban
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpDisplayRegistration: Arbitrary[EtmpDisplayRegistration] = {
    Arbitrary {
      for {
        customerIdentification <- arbitraryEtmpCustomerIdentification.arbitrary
        tradingNames <- Gen.listOfN(3, arbitraryEtmpTradingName.arbitrary)
        clientDetails <- Gen.listOfN(3, arbitraryEtmpClientDetails.arbitrary)
        intermediaryDetails <- arbitraryIntermediaryDetails.arbitrary
        otherAddress <- arbitraryEtmpOtherAddress.arbitrary
        schemeDetails <- arbitraryEtmpDisplaySchemeDetails.arbitrary
        exclusions <- Gen.listOfN(1, arbitraryEtmpExclusion.arbitrary)
        bankDetails <- arbitraryEtmpBankDetails.arbitrary
        adminUse <- arbitraryEtmpAdminUse.arbitrary
      } yield {
        EtmpDisplayRegistration(
          customerIdentification = customerIdentification,
          tradingNames = tradingNames,
          clientDetails = clientDetails,
          intermediaryDetails = Some(intermediaryDetails),
          otherAddress = Some(otherAddress),
          schemeDetails = schemeDetails,
          exclusions = exclusions,
          bankDetails = bankDetails,
          adminUse = adminUse
        )
      }
    }
  }

  implicit lazy val arbitraryRegistrationWrapper: Arbitrary[RegistrationWrapper] = {
    Arbitrary {
      for {
        vatInfo <- arbitraryVatCustomerInfo.arbitrary
        etmpDisplayRegistration <- arbitraryEtmpDisplayRegistration.arbitrary
      } yield {
        RegistrationWrapper(
          vatInfo = vatInfo,
          etmpDisplayRegistration = etmpDisplayRegistration
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpEuRegistrationDetails: Arbitrary[EtmpEuRegistrationDetails] = {
    Arbitrary {
      for {
        countryOfRegistration <- arbitraryCountry.arbitrary.map(_.code)
        traderId <- arbitraryVatNumberTraderId.arbitrary
        tradingName <- arbitraryEtmpTradingName.arbitrary.map(_.tradingName)
        fixedEstablishmentAddressLine1 <- Gen.alphaStr
        fixedEstablishmentAddressLine2 <- Gen.alphaStr
        townOrCity <- Gen.alphaStr
        regionOrState <- Gen.alphaStr
        postcode <- Gen.alphaStr
      } yield {
        EtmpEuRegistrationDetails(
          countryOfRegistration = countryOfRegistration,
          traderId = traderId,
          tradingName = tradingName,
          fixedEstablishmentAddressLine1 = fixedEstablishmentAddressLine1,
          fixedEstablishmentAddressLine2 = Some(fixedEstablishmentAddressLine2),
          townOrCity = townOrCity,
          regionOrState = Some(regionOrState),
          postcode = Some(postcode)
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpSchemeDetails: Arbitrary[EtmpSchemeDetails] = {
    Arbitrary {
      for {
        commencementDate <- arbitrary[LocalDate].map(_.toString)
        euRegistrationDetails <- Gen.listOfN(3, arbitraryEtmpEuRegistrationDetails.arbitrary)
        previousEURegistrationDetails <- Gen.listOfN(3, arbitraryEtmpPreviousEuRegistrationDetails.arbitrary)
        contactName <- Gen.alphaStr
        businessTelephoneNumber <- Gen.alphaNumStr
        businessEmailId <- Gen.alphaStr
        nonCompliant <- Gen.oneOf("1", "2")
      } yield {
        EtmpSchemeDetails(
          commencementDate = commencementDate,
          euRegistrationDetails = euRegistrationDetails,
          previousEURegistrationDetails = previousEURegistrationDetails,
          contactName = contactName,
          businessTelephoneNumber = businessTelephoneNumber,
          businessEmailId = businessEmailId,
          websites = Some(Seq.empty),
          nonCompliantReturns = Some(nonCompliant),
          nonCompliantPayments = Some(nonCompliant)
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpRegistrationRequest: Arbitrary[EtmpRegistrationRequest] = {
    Arbitrary {
      for {
        administration <- arbitraryEtmpAdministration.arbitrary
        customerIdentification <- arbitraryEtmpCustomerIdentification.arbitrary
        tradingNames <- Gen.listOfN(3, arbitraryEtmpTradingName.arbitrary)
        intermediaryDetails <- arbitraryIntermediaryDetails.arbitrary
        otherAddress <- arbitraryEtmpOtherAddress.arbitrary
        schemeDetails <- arbitraryEtmpSchemeDetails.arbitrary
        bankDetails <- arbitraryEtmpBankDetails.arbitrary
      } yield {
        EtmpRegistrationRequest(
          administration = administration,
          customerIdentification = customerIdentification,
          tradingNames = tradingNames,
          intermediaryDetails = Some(intermediaryDetails),
          otherAddress = Some(otherAddress),
          schemeDetails = schemeDetails,
          bankDetails = bankDetails
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpAmendRegistrationChangeLog: Arbitrary[EtmpAmendRegistrationChangeLog] =
    Arbitrary {
      for {
        tradingNames <- arbitrary[Boolean]
        fixedEstablishments <- arbitrary[Boolean]
        contactDetails <- arbitrary[Boolean]
        bankDetails <- arbitrary[Boolean]
        reRegistration <- arbitrary[Boolean]
        otherAddress <- arbitrary[Boolean]
      } yield EtmpAmendRegistrationChangeLog(tradingNames, fixedEstablishments, contactDetails, bankDetails, reRegistration, otherAddress)
    }

  implicit lazy val arbitraryEuTaxReference: Gen[String] = {
    Gen.listOfN(maxEuTaxReferenceLength, Gen.alphaNumChar).map(_.mkString)
  }

  implicit lazy val arbitraryAmendRegistrationResponse: Arbitrary[AmendRegistrationResponse] = {
    Arbitrary {
      for {
        processingDateTime <- arbitrary[LocalDateTime]
        formBundleNumber <- arbitrary[String]
        vrn <- arbitraryVrn.arbitrary
        intReference <- arbitrary[String]
        businessPartner <- arbitrary[String]
      } yield {
        AmendRegistrationResponse(
          processingDateTime = processingDateTime,
          formBundleNumber = formBundleNumber,
          vrn = vrn.vrn,
          intReference = intReference,
          businessPartner = businessPartner
        )
      }
    }
  }

  implicit lazy val arbitraryEtmpExclusionDetails: Arbitrary[EtmpExclusionDetails] = {
    Arbitrary {
      for {
        exclusionRequestDate <- arbitrary[LocalDate]
      } yield {
        EtmpExclusionDetails(
          exclusionRequestDate = Some(exclusionRequestDate)
        )
      }
    }
  }
  
  implicit lazy val arbitraryPeriod: Arbitrary[Period] = {
    Arbitrary {
      for {
        year <- Gen.choose(2022, 2099)
        month <- Gen.oneOf(Month.values.toSeq)
      } yield StandardPeriod(
        year = year,
        month = month
      )
    }
  }

  implicit lazy val arbitraryReturn: Arbitrary[Return] = {
    Arbitrary {
      for {
        period <- arbitraryPeriod.arbitrary
        submissionStatus <- Gen.oneOf(SubmissionStatus.values)
      } yield {
        Return(
          period = period,
          firstDay = period.firstDay,
          lastDay = period.lastDay,
          dueDate = period.paymentDeadline,
          submissionStatus = submissionStatus,
          inProgress = false,
          isOldest = false
        )
      }
    }
  }

  lazy val arbitraryIossNumber: Arbitrary[String] = {
    Arbitrary {
      for {
        iossNumber <- Gen.listOfN(7, Gen.numChar).map(_.mkString)
      } yield {
        s"IM900$iossNumber"
      }
    }
  }
  
  implicit lazy val arbitraryCurrentReturns: Arbitrary[CurrentReturns] = {
    Arbitrary {
      for {
        iossNumber <- arbitraryIossNumber.arbitrary
        incompleteReturns <- Gen.listOfN(2, arbitraryReturn.arbitrary)
        completedReturns <- Gen.listOfN(2, arbitraryReturn.arbitrary)
      } yield {
        CurrentReturns(
          iossNumber = iossNumber,
          incompleteReturns = incompleteReturns,
          completedReturns = completedReturns,
          finalReturnsCompleted = false
        )
      }
    }
  }

  implicit lazy val arbitraryPartialReturnPeriod: Arbitrary[PartialReturnPeriod] = {
    Arbitrary {
      for {
        firstDay <- arbitraryDate.arbitrary
        lastDay <- arbitraryDate.arbitrary
        year <- arbitraryDate.arbitrary.map(_.getYear)
        month <- arbitraryDate.arbitrary.map(_.getMonth)
      } yield {
        PartialReturnPeriod(
          firstDay = firstDay,
          lastDay = lastDay,
          year = year,
          month = month
        )
      }
    }
  }

  implicit lazy val arbitraryMatch: Arbitrary[Match] = {
    Arbitrary {
      for {
        traderId <- arbitraryTraderId.arbitrary
        intermediary <- Gen.alphaNumStr
        exclusionStatusCode <- Gen.oneOf(ExclusionReason.values)
        exclusionDecisionDate <- arbitraryDate.arbitrary
        exclusionEffectiveDate <- arbitraryDate.arbitrary
        memberState = arbitraryCountry.arbitrary.sample.head.code
      } yield {
        Match(
          traderId = traderId,
          intermediary = Some(intermediary),
          memberState = memberState,
          exclusionStatusCode = Some(exclusionStatusCode.numberValue),
          exclusionDecisionDate = Some(exclusionDecisionDate.toString),
          exclusionEffectiveDate = Some(exclusionEffectiveDate.toString),
          nonCompliantReturns = None,
          nonCompliantPayments = None
        )
      }
    }
  }

  implicit lazy val arbitraryTraderId: Arbitrary[TraderId] = {
    Arbitrary {
      for {
        traderId <- Gen.alphaNumStr
      } yield {
        TraderId(traderId = traderId)
      }
    }
  }

  implicit lazy val arbitraryCompositeAccount: Arbitrary[CompositeAccount] = {
    Arbitrary {
      for {
        tradingNames <- Gen.listOfN(3, arbitraryTradingName.arbitrary.map(x => TradingName(x.name)))
        contactDetails <- arbitraryContactDetails.arbitrary
        bankDetails <- arbitraryBankDetails.arbitrary
      } yield {
        CompositeAccount(
          tradingNames = tradingNames,
          contactDetails = contactDetails,
          bankDetails = bankDetails
        )
      }
    }
  }
}
