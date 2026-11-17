package com.gledhills.calendar.store;

import com.gledhills.calendar.controller.ServletAdapter;
import com.gledhills.calendar.utils.Logger;
import com.gledhills.calendar.utils.PatrolData;
import com.gledhills.calendar.utils.SessionData;
import com.gledhills.calendar.utils.SqlWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A password reset revokes the old password.
 *
 * <p>It did not. {@code updatePassword} wrote the cleartext column alone and left the hash holding
 * the PREVIOUS password, so {@code judgeCredentials} - which tries the hash first and falls
 * through to the cleartext when it does not match - accepted both from then on. A member who reset
 * because they feared somebody had their password had revoked nothing. 160 members across 28
 * resorts are in that state, surfacing at about six logins a day.
 *
 * <p>It also wrote a readable password into the column the site is in the middle of emptying, so
 * every reset undid a little of that work.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
class PasswordResetRevokesTheOldOneTest {

  private static final String DIRECTOR_ID = "123456";
  private static final String MEMBER = "990401";
  private static final String OLD_PASSWORD = "OldWinter21";
  private static final String NEW_PASSWORD = "NewSpring22";

  @BeforeEach
  void setUp() {
    cleanUp();
    createMemberWithPassword(OLD_PASSWORD);
  }

  @AfterEach
  void cleanUp() {
    withPatrolData((log, patrolData) -> {
      try {
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "removeResetTestMember",
                                "DELETE FROM roster WHERE IDNumber = '" + MEMBER + "'");
      }
      catch (Exception e) {
        throw new AssertionError("could not clean up", e);
      }
    });
  }

  /** The point of the whole change. */
  @Test
  void theOldPasswordStopsWorkingAfterAReset() {
    withPatrolData((log, patrolData) -> {
      SessionData sessionData = sessionData(log);
      assertTrue(patrolData.isValidLogin(null, "Sample", MEMBER, OLD_PASSWORD, sessionData),
                 "precondition: the old password works");

      reset(patrolData, sessionData, NEW_PASSWORD);

      assertTrue(patrolData.isValidLogin(null, "Sample", MEMBER, NEW_PASSWORD, sessionData),
                 "the new password must work");
      assertFalse(patrolData.isValidLogin(null, "Sample", MEMBER, OLD_PASSWORD, sessionData),
                  "and the OLD password must not - revoking it is what a reset is for");
    });
  }

  /** No readable password is left behind, so a reset no longer undoes the cleartext cleanup. */
  @Test
  void noCleartextIsLeftBehind() {
    withPatrolData((log, patrolData) -> {
      reset(patrolData, sessionData(log), NEW_PASSWORD);

      assertEquals("", storedColumn(patrolData, "Password"),
                   "the cleartext column should be empty");
      assertFalse(storedColumn(patrolData, "newPassword").isEmpty(),
                  "and the hash should be set");
    });
  }

  /**
   * The blank cleartext must not hand the account to anyone typing the member's surname. That
   * path requires BOTH columns empty, and the hash is set - but it is the kind of thing worth a
   * test rather than a reading of the code.
   */
  @Test
  void theBlankCleartextDoesNotOpenTheLastNameRoute() {
    withPatrolData((log, patrolData) -> {
      SessionData sessionData = sessionData(log);
      reset(patrolData, sessionData, NEW_PASSWORD);

      assertFalse(patrolData.isValidLogin(null, "Sample", MEMBER, "Test" + MEMBER, sessionData),
                  "the surname must not become a credential");
      assertFalse(patrolData.isValidLogin(null, "Sample", MEMBER, "", sessionData),
                  "nor an empty submission");
    });
  }

  /** Case-insensitivity is unchanged - this is not the change to alter that behaviour in. */
  @Test
  void caseStillDoesNotMatter() {
    withPatrolData((log, patrolData) -> {
      SessionData sessionData = sessionData(log);
      reset(patrolData, sessionData, NEW_PASSWORD);

      assertTrue(patrolData.isValidLogin(null, "Sample", MEMBER, NEW_PASSWORD.toUpperCase(),
                                         sessionData),
                 "as it did not before the change");
    });
  }

  // ---------------------------------------------------------------- helpers

  private void reset(PatrolData patrolData, SessionData sessionData, String password) {
    try {
      Roster member = patrolData.getMemberByID(MEMBER);
      assertNotNull(member, "the test member should be on the roster");
      member.updatePassword(patrolData.getConnection(), "Sample", password, sessionData);
    }
    catch (Exception e) {
      throw new AssertionError("reset failed", e);
    }
  }

  private String storedColumn(PatrolData patrolData, String column) {
    try (Statement st = patrolData.getConnection().createStatement();
         ResultSet rs = st.executeQuery("SELECT IFNULL(" + column + ",'') AS v FROM roster "
                                          + "WHERE IDNumber = '" + MEMBER + "'")) {
      return rs.next() ? rs.getString("v").trim() : "(no row)";
    }
    catch (Exception e) {
      throw new AssertionError("could not read " + column, e);
    }
  }

  /** Created through the Roster builder, which hashes as well - an ordinary account to start. */
  private void createMemberWithPassword(String password) {
    withPatrolData((log, patrolData) -> {
      try {
        Roster member = new Roster(log);
        member.memberData[Roster.ID_NUM] = MEMBER;
        member.setFirst("Reset");
        member.setLast("Test" + MEMBER);
        member.setEmail(MEMBER + "@example.com");
        member.setClassification("BAS");
        member.setCommitment("2");
        member.setDirector("");
        member.setInstructor("0");
        member.setPassword(password);
        SqlWriter.executeUpdate(log, patrolData.getConnection(), "createResetTestMember",
                                member.getInsertSQLString("Sample", sessionData(log)));
      }
      catch (Exception e) {
        throw new AssertionError("could not create the test member", e);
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
    Logger log = new Logger(PasswordResetRevokesTheOldOneTest.class, javaxRequest, "GET", "Sample",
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
