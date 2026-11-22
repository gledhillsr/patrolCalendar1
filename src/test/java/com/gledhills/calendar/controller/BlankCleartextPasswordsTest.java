package com.gledhills.calendar.controller;

import com.gledhills.calendar.store.Roster;
import com.gledhills.calendar.utils.Logger;
import com.gledhills.calendar.utils.PatrolData;
import com.gledhills.calendar.utils.SaltUtils;
import com.gledhills.calendar.utils.SessionData;
import com.gledhills.calendar.utils.SqlWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.web.context.WebApplicationContext;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 2 of removing cleartext passwords: blank the cleartext wherever the salted password
 * already stands in for it.
 *
 * <p>What matters is that a blanked member signs in afterwards with the password they use now,
 * and that nobody is blanked whose salted password would not let them in. The job runs against
 * every resort at once and has no undo.
 *
 * <p>Runs the real per-resort method against purpose-made Sample members, restricted to their
 * ids so Sample's own members are not touched. It does not press the site-wide button.
 *
 * <p>The second half covers the same move made one member at a time, at sign-in
 * ({@code PatrolData.retireCleartextOnLogin}), including the one case it must refuse.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
class BlankCleartextPasswordsTest {

  private static final String DIRECTOR_ID = "123456";

  /** Ids no Sample member has. */
  private static final String IN_STEP = "990301";
  private static final String OUT_OF_STEP = "990302";
  private static final String NO_HASH = "990303";
  private static final String SPACE_IN_HASH = "990304";
  private static final String ADDED = "990305";
  private static final String NEW_ID = "990306";
  private static final List<String> ALL =
    List.of(IN_STEP, OUT_OF_STEP, NO_HASH, SPACE_IN_HASH, ADDED, NEW_ID);

  private static final String THEIR_PASSWORD = "SnowPlough7";

  @Autowired
  private WebApplicationContext webApplicationContext;

  @BeforeEach
  void setUp() {
    cleanUp();
  }

  @AfterEach
  void cleanUp() {
    withPatrolData((log, patrolData) -> {
      try {
        for (String id : ALL) {
          SqlWriter.executeUpdate(log, patrolData.getConnection(), "removeBlankTestMember",
                                  "DELETE FROM roster WHERE IDNumber = '" + id + "'");
        }
      }
      catch (Exception e) {
        throw new AssertionError("could not clean up", e);
      }
    });
  }

  /** The one that matters: blanked, and still signs in with the same password. */
  @Test
  void aMatchingCleartextIsBlankedAndTheMemberStillSignsIn() {
    createMember(IN_STEP, THEIR_PASSWORD, hashOf(THEIR_PASSWORD));

    SiteWideConfigurationController.CleartextOutcome outcome = runTheJob();

    assertEquals(1, outcome.blanked, outcome.describe());
    assertEquals("", storedCleartext(IN_STEP), "the cleartext should be gone");
    assertEquals(hashOf(THEIR_PASSWORD), storedHash(IN_STEP), "and the salted one kept");
    withPatrolData((log, patrolData) -> {
      SessionData sessionData = sessionData(log);
      assertTrue(patrolData.isValidLogin(null, "Sample", IN_STEP, THEIR_PASSWORD, sessionData),
                 "their own password must still work");
      assertFalse(patrolData.isValidLogin(null, "Sample", IN_STEP, "wrong", sessionData),
                  "a wrong one must still be refused");
      assertTrue(patrolData.isValidLogin(null, "Sample", IN_STEP, THEIR_PASSWORD.toUpperCase(),
                                         sessionData),
                 "and case still does not matter: SaltUtils lowercases before hashing, just as "
                   + "the cleartext check ignored case - so blanking changes nothing a member types");
    });
  }

  /** A hash of some other password: the cleartext is what works, so it stays. */
  @Test
  void anOutOfStepAccountKeepsItsCleartext() {
    createMember(OUT_OF_STEP, THEIR_PASSWORD, hashOf("theirOldPassword"));

    SiteWideConfigurationController.CleartextOutcome outcome = runTheJob();

    assertEquals(0, outcome.blanked);
    assertEquals(1, outcome.outOfStep, outcome.describe());
    assertEquals(THEIR_PASSWORD, storedCleartext(OUT_OF_STEP), "the cleartext must be kept");
    withPatrolData((log, patrolData) ->
      assertTrue(patrolData.isValidLogin(null, "Sample", OUT_OF_STEP, THEIR_PASSWORD,
                                         sessionData(log)),
                 "and still let them in"));
  }

  /** No salted password: blanking would leave nothing, or the last-name fallback. */
  @Test
  void anAccountWithNoHashKeepsItsCleartext() {
    createMember(NO_HASH, THEIR_PASSWORD, "");

    SiteWideConfigurationController.CleartextOutcome outcome = runTheJob();

    assertEquals(0, outcome.blanked);
    assertEquals(1, outcome.noHash, outcome.describe());
    assertEquals(THEIR_PASSWORD, storedCleartext(NO_HASH));
  }

  /**
   * SaltUtils trims and lowercases before hashing, so a hash made from "SnowPlough7 " is the
   * hash of "snowplough7" - the same one sign-in computes. Pinned because the job's safety rests
   * on hashing the cleartext exactly the way sign-in hashes what is typed.
   */
  @Test
  void spacingAndCaseInTheStoredPasswordStillMatch() {
    createMember(SPACE_IN_HASH, " " + THEIR_PASSWORD.toUpperCase() + " ", hashOf(THEIR_PASSWORD));

    SiteWideConfigurationController.CleartextOutcome outcome = runTheJob();

    assertEquals(1, outcome.blanked, outcome.describe());
    withPatrolData((log, patrolData) ->
      assertTrue(patrolData.isValidLogin(null, "Sample", SPACE_IN_HASH, THEIR_PASSWORD,
                                         sessionData(log)),
                 "they still sign in"));
  }

  /** The counts, and idempotence: a second run finds nothing to blank. */
  @Test
  void itCountsWhatRemainsAndASecondRunDoesNothing() {
    createMember(IN_STEP, THEIR_PASSWORD, hashOf(THEIR_PASSWORD));
    createMember(OUT_OF_STEP, THEIR_PASSWORD, hashOf("theirOldPassword"));
    createMember(NO_HASH, THEIR_PASSWORD, "");

    SiteWideConfigurationController.CleartextOutcome first = runTheJob();
    assertEquals(1, first.blanked);
    assertEquals(2, first.remaining(), first.describe());

    SiteWideConfigurationController.CleartextOutcome second = runTheJob();
    assertEquals(0, second.blanked, "nothing left to blank: " + second.describe());
    assertEquals(2, second.remaining(), "and the same two remain");
  }

  // ------------------------------------------------------------------ at sign-in

  /** Signed in by the cleartext alone: given a salted password, cleartext blanked. */
  @Test
  void signingInWithACleartextOnlyPasswordUpgradesIt() {
    createMember(NO_HASH, THEIR_PASSWORD, "");

    assertTrue(signIn(NO_HASH, THEIR_PASSWORD), "the sign-in itself succeeds");

    assertEquals("", storedCleartext(NO_HASH), "cleartext blanked");
    assertEquals(hashOf(THEIR_PASSWORD), storedHash(NO_HASH), "salted password stored");
    assertTrue(signIn(NO_HASH, THEIR_PASSWORD), "and the same password works next time");
  }

  /** Signed in by the hash with the same password still in cleartext: cleartext blanked. */
  @Test
  void signingInByTheHashBlanksAMatchingCleartext() {
    createMember(IN_STEP, THEIR_PASSWORD, hashOf(THEIR_PASSWORD));

    assertTrue(signIn(IN_STEP, THEIR_PASSWORD.toUpperCase()), "case still does not matter");

    assertEquals("", storedCleartext(IN_STEP));
    assertEquals(hashOf(THEIR_PASSWORD), storedHash(IN_STEP), "hash untouched");
  }

  /**
   * Out of step, signed in with the cleartext - the newer password, from a reset. The stale hash
   * is replaced, so the OLD password stops working: what the reset was meant to do all along.
   */
  @Test
  void signingInWithTheNewerCleartextRevokesTheStaleHash() {
    createMember(OUT_OF_STEP, THEIR_PASSWORD, hashOf("theirOldPassword"));

    assertTrue(signIn(OUT_OF_STEP, THEIR_PASSWORD));

    assertEquals("", storedCleartext(OUT_OF_STEP));
    assertEquals(hashOf(THEIR_PASSWORD), storedHash(OUT_OF_STEP));
    assertFalse(signIn(OUT_OF_STEP, "theirOldPassword"), "the old password is revoked");
    assertTrue(signIn(OUT_OF_STEP, THEIR_PASSWORD), "the new one works");
  }

  /**
   * Out of step, signed in with the OLD password by the stale hash. Nothing changes: blanking
   * would undo the reset, and could let whoever knew the old password lock the owner out.
   */
  @Test
  void signingInWithTheOldPasswordLeavesTheNewerCleartextAlone() {
    createMember(OUT_OF_STEP, THEIR_PASSWORD, hashOf("theirOldPassword"));

    assertTrue(signIn(OUT_OF_STEP, "theirOldPassword"), "the old password still gets in");

    assertEquals(THEIR_PASSWORD, storedCleartext(OUT_OF_STEP), "the newer password is kept");
    assertEquals(hashOf("theirOldPassword"), storedHash(OUT_OF_STEP), "and so is the hash");
  }

  /** A failed sign-in writes nothing. */
  @Test
  void aWrongPasswordChangesNothing() {
    createMember(NO_HASH, THEIR_PASSWORD, "");

    assertFalse(signIn(NO_HASH, "wrong"));

    assertEquals(THEIR_PASSWORD, storedCleartext(NO_HASH));
    assertEquals("", storedHash(NO_HASH));
  }

  // ------------------------------------------------------------------ when the roster is written

  /** Add Patroller with a password: salted only, no cleartext. */
  @Test
  void addingAPatrollerWithAPasswordStoresNoCleartext() {
    insertThroughTheRosterBuilder(ADDED, THEIR_PASSWORD, null);

    assertEquals("", storedCleartext(ADDED), "no cleartext is written");
    assertEquals(hashOf(THEIR_PASSWORD), storedHash(ADDED), "only the salted password");
    assertTrue(signIn(ADDED, THEIR_PASSWORD), "and it signs in");
  }

  /**
   * Add Patroller with no password: no salted password either, so the last-name fallback for
   * members with no password applies. It used to store the hash of an EMPTY password - which a
   * blank password box then matched.
   */
  @Test
  void addingAPatrollerWithNoPasswordStoresNoHashOfNothing() {
    insertThroughTheRosterBuilder(ADDED, " ", null);

    assertEquals("", storedHash(ADDED), "no hash of an empty password");
    assertFalse(signIn(ADDED, ""), "a blank password must not sign in");
    assertTrue(signIn(ADDED, "Test" + ADDED), "the last-name fallback applies instead");
  }

  /**
   * Change ID Number re-inserts the member through the same builder. For a member with no
   * cleartext it used to recompute the hash from the empty cleartext column - wiping out their
   * real password. It must carry the salted password across.
   */
  @Test
  void changingIdNumberCarriesTheSaltedPasswordAcross() {
    insertThroughTheRosterBuilder(NEW_ID, "", hashOf(THEIR_PASSWORD));

    assertEquals(hashOf(THEIR_PASSWORD), storedHash(NEW_ID), "the salted password must survive");
    assertTrue(signIn(NEW_ID, THEIR_PASSWORD), "and still sign them in");
    assertFalse(signIn(NEW_ID, ""), "while a blank password does not");
  }

  /** A password change on My Info: salted only, cleartext blanked, old password gone. */
  @Test
  void changingAPasswordOnMyInfoStoresNoCleartext() {
    createMember(IN_STEP, THEIR_PASSWORD, hashOf(THEIR_PASSWORD));

    updateThroughTheRosterBuilder(IN_STEP, "BrandNew42");

    assertEquals("", storedCleartext(IN_STEP), "no cleartext is written");
    assertEquals(hashOf("BrandNew42"), storedHash(IN_STEP));
    assertTrue(signIn(IN_STEP, "BrandNew42"), "the new password works");
    assertFalse(signIn(IN_STEP, THEIR_PASSWORD), "the old one does not");
  }

  /** An ordinary My Info save with the password box left empty changes no password. */
  @Test
  void aSaveWithNoPasswordTypedLeavesThePasswordAlone() {
    createMember(IN_STEP, "", hashOf(THEIR_PASSWORD));

    updateThroughTheRosterBuilder(IN_STEP, "");

    assertEquals(hashOf(THEIR_PASSWORD), storedHash(IN_STEP));
    assertTrue(signIn(IN_STEP, THEIR_PASSWORD));
  }

  /** A row already holding the hash of an empty password (written before this was fixed). */
  @Test
  void aStoredHashOfNothingDoesNotLetABlankPasswordIn() {
    createMember(NO_HASH, "", hashOf(""));

    assertFalse(signIn(NO_HASH, ""), "a blank password must not sign in");
    assertTrue(signIn(NO_HASH, "Test" + NO_HASH),
               "it counts as no password, so the last-name fallback applies as for any other "
                 + "member without one");
  }

  // ------------------------------------------------------------------ helpers

  private SiteWideConfigurationController.CleartextOutcome runTheJob() {
    SiteWideConfigurationController.CleartextOutcome[] found =
      new SiteWideConfigurationController.CleartextOutcome[1];
    withPatrolData((log, patrolData) -> {
      try {
        found[0] = SiteWideConfigurationController.blankMatchingCleartext(
          patrolData.getConnection(), sessionData(log), ALL);
      }
      catch (Exception e) {
        throw new AssertionError("the job failed", e);
      }
    });
    return found[0];
  }

  /** Through Roster.getInsertSQLString - the builder Add Patroller and Change ID Number use. */
  private void insertThroughTheRosterBuilder(String id, String password, String carriedHash) {
    withPatrolData((log, patrolData) -> {
      try {
        Roster member = new Roster(log);
        member.memberData[Roster.ID_NUM] = id;
        member.setFirst("Blank");
        member.setLast("Test" + id);
        member.setEmail(id + "@example.com");
        member.setClassification("BAS");
        member.setCommitment("2");
        member.setDirector("");
        member.setInstructor("0");
        member.memberData[Roster.PASSWORD] = password;
        if (carriedHash != null) {
          member.memberData[Roster.NEW_PASSWORD] = carriedHash;   //as read from the old row
        }
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "insertBlankTestMember",
                                member.getInsertSQLString("Sample", sessionData(log)));
      }
      catch (Exception e) {
        throw new AssertionError("could not insert " + id, e);
      }
    });
  }

  /** Through Roster.getUpdateSQLString, as My Info saves: re-read, set the typed password, save. */
  private void updateThroughTheRosterBuilder(String id, String typedPassword) {
    withPatrolData((log, patrolData) -> {
      try {
        Roster member = patrolData.getMemberByID(id);
        if (typedPassword != null && !typedPassword.trim().isEmpty()) {
          member.memberData[Roster.PASSWORD] = typedPassword;
        }
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "updateBlankTestMember",
                                member.getUpdateSQLString("Sample", sessionData(log)));
      }
      catch (Exception e) {
        throw new AssertionError("could not update " + id, e);
      }
    });
  }

  private boolean signIn(String id, String password) {
    boolean[] ok = new boolean[1];
    withPatrolData((log, patrolData) ->
      ok[0] = patrolData.isValidLogin(null, "Sample", id, password, sessionData(log)));
    return ok[0];
  }

  private String hashOf(String password) {
    String[] hash = new String[1];
    withPatrolData((log, patrolData) -> {
      try {
        hash[0] = new SaltUtils().hashPassword(sessionData(log), password);
      }
      catch (Exception e) {
        throw new AssertionError("could not hash", e);
      }
    });
    return hash[0];
  }

  private String storedHash(String id) {
    return columnOf(id, "newPassword");
  }

  private String storedCleartext(String id) {
    return columnOf(id, "Password");
  }

  private String columnOf(String id, String column) {
    String[] found = new String[] {""};
    withPatrolData((log, patrolData) -> {
      try (Statement st = patrolData.getConnection().createStatement();
           ResultSet rs = st.executeQuery("SELECT IFNULL(" + column + ",'') AS v FROM roster "
                                            + "WHERE IDNumber = '" + id + "'")) {
        if (rs.next()) {
          found[0] = rs.getString("v").trim();
        }
      }
      catch (Exception e) {
        throw new AssertionError("could not read " + column, e);
      }
    });
    return found[0];
  }

  private void createMember(String id, String cleartext, String hash) {
    withPatrolData((log, patrolData) -> {
      try {
        Roster member = new Roster(log);
        member.memberData[Roster.ID_NUM] = id;
        member.setFirst("Blank");
        member.setLast("Test" + id);
        member.setEmail(id + "@example.com");
        member.setClassification("BAS");
        member.setCommitment("2");
        member.setDirector("");
        member.setInstructor("0");
        //written directly rather than through the Roster SQL builder, which would hash the
        //cleartext itself and so could never produce the cleartext-only state under test
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "createBlankTestMember",
                                member.getInsertSQLString("Sample", sessionData(log)));
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "setBlankTestCredentials",
                                "UPDATE roster SET Password = '" + cleartext
                                  + "', newPassword = '" + hash + "' WHERE IDNumber = '" + id + "'");
      }
      catch (Exception e) {
        throw new AssertionError("could not create " + id, e);
      }
    });
  }

  private SessionData sessionData(Logger log) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(directorSession());
    return new SessionData(ServletAdapter.toJavaxRequest(request), null, log);
  }

  private MockHttpSession directorSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("loggedInUserId", DIRECTOR_ID);
    session.setAttribute("loggedInResort", "Sample");
    return session;
  }

  private void withPatrolData(BiConsumer<Logger, PatrolData> work) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(directorSession());
    javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
    Logger log = new Logger(BlankCleartextPasswordsTest.class, javaxRequest, "GET", "Sample",
                            Logger.INFO);
    PatrolData patrolData = new PatrolData("Sample", new SessionData(javaxRequest, null, log), log);
    try {
      work.accept(log, patrolData);
    }
    finally {
      patrolData.close();
    }
  }
}
