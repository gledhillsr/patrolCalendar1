package com.gledhills.calendar.controller;

import com.gledhills.calendar.store.Roster;
import com.gledhills.calendar.utils.Logger;
import com.gledhills.calendar.utils.PatrolData;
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
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 1 of removing cleartext passwords: give a salted one to everybody who has only cleartext.
 *
 * <p>The thing that actually matters is the last test - that a member signs in afterwards with
 * the password they already use. Everything else is bookkeeping; getting that wrong locks real
 * patrollers out of their own accounts, and the job is run against 44 resorts at once.
 *
 * <p>This exercises the conversion through the same {@code SaltUtils} the site signs in with,
 * against purpose-made Sample members that are removed afterwards. It does not press the
 * site-wide button, which would walk every resort.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
class HashCleartextPasswordsTest {

  private static final String DIRECTOR_ID = "123456";

  /** Ids no Sample member has. */
  private static final String CLEARTEXT_ONLY = "990301";
  private static final String ALREADY_HASHED = "990302";
  private static final String NO_PASSWORD_AT_ALL = "990303";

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
        for (String id : new String[] {CLEARTEXT_ONLY, ALREADY_HASHED, NO_PASSWORD_AT_ALL}) {
          SqlWriter.executeUpdate(log, patrolData.getConnection(), "removeHashTestMember",
                                  "DELETE FROM roster WHERE IDNumber = '" + id + "'");
        }
      }
      catch (Exception e) {
        throw new AssertionError("could not clean up", e);
      }
    });
  }

  /** The job fills in the gap, and leaves the cleartext alone - nothing is deleted in phase 1. */
  @Test
  void aCleartextOnlyMemberGainsAHashAndKeepsTheirCleartext() {
    createMember(CLEARTEXT_ONLY, THEIR_PASSWORD, "");

    runTheConversion();

    assertFalse(storedHash(CLEARTEXT_ONLY).isEmpty(), "they should now have a salted password");
    assertEquals(THEIR_PASSWORD, storedCleartext(CLEARTEXT_ONLY),
                 "and the cleartext must be left exactly as it was - it is the only way back "
                   + "until these have been seen to work");
  }

  /** An account that already has a hash is not touched, in sync or not. */
  @Test
  void anAccountThatAlreadyHasAHashIsLeftAlone() {
    createMember(ALREADY_HASHED, "somethingElse", "an-existing-hash-value");

    runTheConversion();

    assertEquals("an-existing-hash-value", storedHash(ALREADY_HASHED),
                 "a drifted account's hash must not be overwritten from its cleartext - which of "
                   + "the two is their real password cannot be decided from the data");
  }

  /** Nobody is given a password they did not have. */
  @Test
  void anAccountWithNoPasswordAtAllStaysThatWay() {
    createMember(NO_PASSWORD_AT_ALL, "", "");

    runTheConversion();

    assertTrue(storedHash(NO_PASSWORD_AT_ALL).isEmpty(),
               "an empty cleartext must not be hashed into a usable credential");
  }

  /** Idempotent on the columns: a second run finds nothing left to do. */
  @Test
  void runningItTwiceChangesNothingTheSecondTime() {
    createMember(CLEARTEXT_ONLY, THEIR_PASSWORD, "");

    runTheConversion();
    String afterFirst = storedHash(CLEARTEXT_ONLY);
    runTheConversion();

    assertEquals(afterFirst, storedHash(CLEARTEXT_ONLY), "the hash should be unchanged");
  }

  /**
   * The one that matters. After conversion the member signs in with the password they have always
   * used - now by the hash route rather than the cleartext one.
   */
  @Test
  void theMemberCanStillSignInWithTheSamePassword() {
    createMember(CLEARTEXT_ONLY, THEIR_PASSWORD, "");
    runTheConversion();

    withPatrolData((log, patrolData) -> {
      SessionData sessionData = sessionData(log);
      assertTrue(patrolData.isValidLogin(null, "Sample", CLEARTEXT_ONLY, THEIR_PASSWORD, sessionData),
                 "their own password must still work after the conversion");
      assertTrue(patrolData.isValidLogin(null, "Sample", CLEARTEXT_ONLY,
                                         THEIR_PASSWORD.toUpperCase(), sessionData),
                 "and case still does not matter, as it did not before");
      assertFalse(patrolData.isValidLogin(null, "Sample", CLEARTEXT_ONLY, "wrong", sessionData),
                  "while a wrong password is still refused");
    });
  }

  // ------------------------------------------------------------------ helpers

  /** The conversion itself, run against Sample only - the same SQL the site-wide job uses. */
  private void runTheConversion() {
    withPatrolData((log, patrolData) -> {
      try {
        Connection c = patrolData.getConnection();
        com.gledhills.calendar.utils.SaltUtils saltShaker =
          new com.gledhills.calendar.utils.SaltUtils();
        SessionData sessionData = sessionData(log);

        try (Statement select = c.createStatement();
             ResultSet rows = select.executeQuery(
               "SELECT IDNumber, Password FROM roster "
                 + "WHERE TRIM(IFNULL(Password,'')) <> '' AND TRIM(IFNULL(newPassword,'')) = '' "
                 + "AND IDNumber IN ('" + CLEARTEXT_ONLY + "','" + ALREADY_HASHED + "','"
                 + NO_PASSWORD_AT_ALL + "')")) {
          while (rows.next()) {
            String hash = saltShaker.hashPassword(sessionData, rows.getString("Password"));
            SqlWriter.executeUpdate(log, c, "testHashPassword",
                                    "UPDATE roster SET newPassword = '" + hash
                                      + "' WHERE IDNumber = '" + rows.getString("IDNumber") + "'");
          }
        }
      }
      catch (Exception e) {
        throw new AssertionError("conversion failed", e);
      }
    });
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
        member.setFirst("Hash");
        member.setLast("Test" + id);
        member.setEmail(id + "@example.com");
        member.setClassification("BAS");
        member.setCommitment("2");
        member.setDirector("");
        member.setInstructor("0");
        //written directly rather than through the Roster SQL builder, which would hash the
        //cleartext itself and so could never produce the cleartext-only state under test
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "createHashTestMember",
                                member.getInsertSQLString("Sample", sessionData(log)));
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "setHashTestCredentials",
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
    Logger log = new Logger(HashCleartextPasswordsTest.class, javaxRequest, "GET", "Sample",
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
