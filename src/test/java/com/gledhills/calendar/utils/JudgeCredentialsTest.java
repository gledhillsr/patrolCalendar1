package com.gledhills.calendar.utils;

import org.junit.jupiter.api.Test;

import static com.gledhills.calendar.utils.PatrolData.LoginOutcome;
import static com.gledhills.calendar.utils.PatrolData.judgeCredentials;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The login page used to accept a member's last name as their password even when the account had a
 * real password set.  Last names are printed on the member list and the calendar, so that was a
 * one-step takeover of any account.  These tests pin the narrowed rule.
 */
class JudgeCredentialsTest {

    private static final String HASH_OF_CORRECT = "aaaa1111hashofcorrectpassword";
    private static final String HASH_OF_WRONG = "bbbb2222hashofsomethingelse";

    @Test
    void lastNameIsRejectedWhenTheAccountHasAHashedPassword() {
        LoginOutcome outcome = judgeCredentials(
            "", HASH_OF_CORRECT, HASH_OF_WRONG, "Gledhill", "Gledhill");

        assertEquals(LoginOutcome.REJECTED, outcome,
                     "last name must not unlock an account that has a password");
    }

    @Test
    void lastNameIsRejectedWhenTheAccountHasAPlaintextPassword() {
        LoginOutcome outcome = judgeCredentials(
            "realPassword", "", null, "Gledhill", "Gledhill");

        assertEquals(LoginOutcome.REJECTED, outcome,
                     "last name must not unlock an account that has a password");
    }

    @Test
    void lastNameStillWorksForAnAccountWithNoPasswordAtAll() {
        //members migrated in without credentials still need a way in
        LoginOutcome outcome = judgeCredentials("", null, null, "Gledhill", "gledhill");

        assertEquals(LoginOutcome.LAST_NAME_NO_PASSWORD_SET, outcome);
    }

    @Test
    void blankLastNameCannotBeUsedAsACredential() {
        //an account with no password and no last name must not be openable with an empty password
        assertEquals(LoginOutcome.REJECTED, judgeCredentials("", "", null, "", ""));
        assertEquals(LoginOutcome.REJECTED, judgeCredentials("", "", null, "   ", "   "));
        assertEquals(LoginOutcome.REJECTED, judgeCredentials("", "", null, null, ""));
    }

    @Test
    void correctHashedPasswordIsAccepted() {
        assertEquals(LoginOutcome.HASHED_PASSWORD,
                     judgeCredentials("", HASH_OF_CORRECT, HASH_OF_CORRECT, "Gledhill", "whatever"));
    }

    @Test
    void wrongPasswordIsRejectedEvenWhenBothCredentialsExist() {
        assertEquals(LoginOutcome.REJECTED,
                     judgeCredentials("realPassword", HASH_OF_CORRECT, HASH_OF_WRONG, "Gledhill", "guess"));
    }

    @Test
    void legacyPlaintextPasswordStillWorks() {
        assertEquals(LoginOutcome.PLAINTEXT_PASSWORD,
                     judgeCredentials("realPassword", "", null, "Gledhill", "realPassword"));
    }

    @Test
    void aHashedAccountIsNotUnlockedByItsOwnPlaintextColumnBeingBlank() {
        //blank plaintext column must not be treated as "matches an empty submission"
        assertEquals(LoginOutcome.REJECTED,
                     judgeCredentials("", HASH_OF_CORRECT, HASH_OF_WRONG, "Gledhill", ""));
    }
    /**
     * The hash is tried first, but a hash that does NOT match falls through to the cleartext
     * column rather than rejecting - there is no else. So when both are stored and they disagree,
     * the account has two live passwords. That is told apart from an ordinary legacy account so
     * the login can log it and the size of the problem is knowable.
     */
    @Test
    void cleartextAcceptedDespiteADifferentStoredHashIsCalledOut() {
        assertEquals(LoginOutcome.PLAINTEXT_PASSWORD_DESPITE_HASH,
                     judgeCredentials("newPassword", HASH_OF_CORRECT, HASH_OF_WRONG,
                                      "Gledhill", "newPassword"),
                     "the hash disagrees with the password that just worked");
    }

    /** With no hash stored there is nothing to have drifted - that is an ordinary legacy account. */
    @Test
    void cleartextWithNoStoredHashIsStillTheOrdinaryCase() {
        assertEquals(LoginOutcome.PLAINTEXT_PASSWORD,
                     judgeCredentials("realPassword", "", null, "Gledhill", "realPassword"));
        assertEquals(LoginOutcome.PLAINTEXT_PASSWORD,
                     judgeCredentials("realPassword", "   ", null, "Gledhill", "realPassword"),
                     "a blank-ish hash column is no hash at all");
    }

    /** The matching hash still wins, and is not reported as a stale credential. */
    @Test
    void theHashStillTakesPrecedenceWhenItMatches() {
        assertEquals(LoginOutcome.HASHED_PASSWORD,
                     judgeCredentials("somethingElse", HASH_OF_CORRECT, HASH_OF_CORRECT,
                                      "Gledhill", "correct"));
    }

    /** Still a successful login - this is reporting, not a new way to be locked out. */
    @Test
    void theStaleCredentialCaseIsNotARejection() {
        assertNotEquals(LoginOutcome.REJECTED,
                        judgeCredentials("newPassword", HASH_OF_CORRECT, HASH_OF_WRONG,
                                         "Gledhill", "newPassword"),
                        "whoever is in this state got there through no fault of their own");
    }

}
