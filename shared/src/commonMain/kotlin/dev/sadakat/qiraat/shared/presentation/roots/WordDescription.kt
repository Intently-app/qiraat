package dev.sadakat.qiraat.shared.presentation.roots

import androidx.compose.runtime.Composable
import dev.sadakat.qiraat.core.domain.model.GrammaticalGender
import dev.sadakat.qiraat.core.domain.model.GrammaticalNumber
import dev.sadakat.qiraat.core.domain.model.VerbPerson
import dev.sadakat.qiraat.core.domain.model.VerbTense
import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.model.WordKind
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.root_gender_feminine
import dev.sadakat.qiraat.shared.resources.root_gender_masculine
import dev.sadakat.qiraat.shared.resources.root_kind_action
import dev.sadakat.qiraat.shared.resources.root_kind_allah
import dev.sadakat.qiraat.shared.resources.root_kind_doer
import dev.sadakat.qiraat.shared.resources.root_kind_done_to
import dev.sadakat.qiraat.shared.resources.root_kind_fixed
import dev.sadakat.qiraat.shared.resources.root_kind_intensive
import dev.sadakat.qiraat.shared.resources.root_kind_more_most
import dev.sadakat.qiraat.shared.resources.root_kind_noun
import dev.sadakat.qiraat.shared.resources.root_kind_particle
import dev.sadakat.qiraat.shared.resources.root_kind_place
import dev.sadakat.qiraat.shared.resources.root_kind_quality
import dev.sadakat.qiraat.shared.resources.root_kind_time
import dev.sadakat.qiraat.shared.resources.root_kind_verb
import dev.sadakat.qiraat.shared.resources.root_number_dual
import dev.sadakat.qiraat.shared.resources.root_number_plural
import dev.sadakat.qiraat.shared.resources.root_number_singular
import dev.sadakat.qiraat.shared.resources.root_passive
import dev.sadakat.qiraat.shared.resources.root_person_1p
import dev.sadakat.qiraat.shared.resources.root_person_1s
import dev.sadakat.qiraat.shared.resources.root_person_2fd
import dev.sadakat.qiraat.shared.resources.root_person_2fp
import dev.sadakat.qiraat.shared.resources.root_person_2fs
import dev.sadakat.qiraat.shared.resources.root_person_2md
import dev.sadakat.qiraat.shared.resources.root_person_2mp
import dev.sadakat.qiraat.shared.resources.root_person_2ms
import dev.sadakat.qiraat.shared.resources.root_person_3fd
import dev.sadakat.qiraat.shared.resources.root_person_3fp
import dev.sadakat.qiraat.shared.resources.root_person_3fs
import dev.sadakat.qiraat.shared.resources.root_person_3md
import dev.sadakat.qiraat.shared.resources.root_person_3mp
import dev.sadakat.qiraat.shared.resources.root_person_3ms
import dev.sadakat.qiraat.shared.resources.root_tense_command
import dev.sadakat.qiraat.shared.resources.root_tense_past
import dev.sadakat.qiraat.shared.resources.root_tense_present
import org.jetbrains.compose.resources.stringResource

/** The word's kind and form in plain words: "Verb · past · they", "Noun · feminine · plural". */
@Composable
internal fun WordGrammar.description(): String = listOfNotNull(
    KINDS.getValue(kind),
    tense?.let(TENSES::getValue),
    Res.string.root_passive.takeIf { isPassive },
    person?.let(PERSONS::get),
    gender?.let(GENDERS::getValue),
    number?.let(NUMBERS::getValue),
).map { stringResource(it) }.joinToString(" · ")

private val KINDS = mapOf(
    WordKind.ALLAH to Res.string.root_kind_allah,
    WordKind.VERB to Res.string.root_kind_verb,
    WordKind.NOUN to Res.string.root_kind_noun,
    WordKind.PARTICLE to Res.string.root_kind_particle,
    WordKind.FIXED to Res.string.root_kind_fixed,
    WordKind.DOER to Res.string.root_kind_doer,
    WordKind.DONE_TO to Res.string.root_kind_done_to,
    WordKind.QUALITY to Res.string.root_kind_quality,
    WordKind.INTENSIVE to Res.string.root_kind_intensive,
    WordKind.MORE_MOST to Res.string.root_kind_more_most,
    WordKind.ACTION to Res.string.root_kind_action,
    WordKind.PLACE to Res.string.root_kind_place,
    WordKind.TIME to Res.string.root_kind_time,
)

private val TENSES = mapOf(
    VerbTense.PAST to Res.string.root_tense_past,
    VerbTense.PRESENT to Res.string.root_tense_present,
    VerbTense.COMMAND to Res.string.root_tense_command,
)

private val PERSONS = mapOf(
    VerbPerson(3, GrammaticalGender.MASCULINE, GrammaticalNumber.SINGULAR) to Res.string.root_person_3ms,
    VerbPerson(3, GrammaticalGender.FEMININE, GrammaticalNumber.SINGULAR) to Res.string.root_person_3fs,
    VerbPerson(3, GrammaticalGender.MASCULINE, GrammaticalNumber.DUAL) to Res.string.root_person_3md,
    VerbPerson(3, GrammaticalGender.FEMININE, GrammaticalNumber.DUAL) to Res.string.root_person_3fd,
    VerbPerson(3, GrammaticalGender.MASCULINE, GrammaticalNumber.PLURAL) to Res.string.root_person_3mp,
    VerbPerson(3, GrammaticalGender.FEMININE, GrammaticalNumber.PLURAL) to Res.string.root_person_3fp,
    VerbPerson(2, GrammaticalGender.MASCULINE, GrammaticalNumber.SINGULAR) to Res.string.root_person_2ms,
    VerbPerson(2, GrammaticalGender.FEMININE, GrammaticalNumber.SINGULAR) to Res.string.root_person_2fs,
    VerbPerson(2, GrammaticalGender.MASCULINE, GrammaticalNumber.DUAL) to Res.string.root_person_2md,
    VerbPerson(2, GrammaticalGender.FEMININE, GrammaticalNumber.DUAL) to Res.string.root_person_2fd,
    VerbPerson(2, GrammaticalGender.MASCULINE, GrammaticalNumber.PLURAL) to Res.string.root_person_2mp,
    VerbPerson(2, GrammaticalGender.FEMININE, GrammaticalNumber.PLURAL) to Res.string.root_person_2fp,
    VerbPerson(1, null, GrammaticalNumber.SINGULAR) to Res.string.root_person_1s,
    VerbPerson(1, null, GrammaticalNumber.PLURAL) to Res.string.root_person_1p,
)

private val GENDERS = mapOf(
    GrammaticalGender.MASCULINE to Res.string.root_gender_masculine,
    GrammaticalGender.FEMININE to Res.string.root_gender_feminine,
)

private val NUMBERS = mapOf(
    GrammaticalNumber.SINGULAR to Res.string.root_number_singular,
    GrammaticalNumber.DUAL to Res.string.root_number_dual,
    GrammaticalNumber.PLURAL to Res.string.root_number_plural,
)
