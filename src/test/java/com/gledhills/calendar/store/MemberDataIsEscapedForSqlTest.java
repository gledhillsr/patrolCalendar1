package com.gledhills.calendar.store;

import com.gledhills.calendar.utils.Logger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Member-supplied text cannot break out of the SQL these builders assemble.
 *
 * <p>It could. {@code buildBodyForUpdateQuery} escaped the apostrophe and then wrapped the result
 * in <b>double</b> quotes, so a double quote in any profile field ended the string early - and
 * Address, Spouse and comments are free text on a page every signed-in member can reach. The
 * insert builder next to it used single quotes and was fine; the two had drifted apart in exactly
 * the way their "reflect any change in the other" comments existed to prevent.
 *
 * <p>Backslash is the other half, and no choice of quote character helps: MySQL reads it as an
 * escape unless NO_BACKSLASH_ESCAPES is set, so a value <em>ending</em> in one escapes the closing
 * quote.
 *
 * <p>These assert on the generated SQL rather than on a database round trip, because the point is
 * the shape of the statement - a test that merely saved and re-read the value would pass even
 * while the quoting was wrong, as long as MySQL happened to parse it.
 */
class MemberDataIsEscapedForSqlTest {

  private static final Logger LOG = new Logger(MemberDataIsEscapedForSqlTest.class, Logger.INFO);

  /** The field that made this reachable: free text, on every member's own My Info page. */
  private static Roster memberWithAddress(String address) {
    Roster member = new Roster(LOG);
    member.memberData[Roster.ID_NUM] = "990900";
    member.setFirst("Test");
    member.setLast("Member");
    member.setEmail("test@example.com");
    member.setClassification("BAS");
    member.setCommitment("2");
    member.setDirector("");
    member.setInstructor("0");
    member.memberData[Roster.ADDRESS] = address;
    return member;
  }

  @Test
  void aDoubleQuoteInAnAddressCannotEndTheSqlString() {
    String sql = memberWithAddress("12 \" Street").getUpdateSQLString("Sample", null);

    //the value is inside single quotes, so a double quote is ordinary text
    assertTrue(sql.contains("Address = '12 \" Street'"),
               "the double quote should be data, not punctuation: " + sql);
  }

  /**
   * The injection this closes. Before the fix the value landed inside double quotes, so this
   * terminated the string and the rest became SQL.
   */
  @Test
  void anAddressThatTriesToInjectStaysInsideItsQuotes() {
    String attack = "x\", Director = \"yes";
    String sql = memberWithAddress(attack).getUpdateSQLString("Sample", null);

    //the whole attack, double quotes and all, sits inside one single-quoted literal
    assertTrue(sql.contains("Address = '" + attack + "'"),
               "the attack should be contained as data: " + sql);
    assertFalse(sql.contains("Address = \""),
                "no member value may be wrapped in double quotes: " + sql);
    //Director is assigned once, by its own column. Counting occurrences of the text would be
    //wrong here - the attack string itself contains "Director = " as data.
    assertTrue(sql.contains("Director = ''"),
               "Director keeps its own empty value: " + sql);
  }

  @Test
  void anApostropheIsDoubledAsSqlExpects() {
    String sql = memberWithAddress("O'Keefe Lane").getUpdateSQLString("Sample", null);

    assertTrue(sql.contains("Address = 'O''Keefe Lane'"),
               "an apostrophe is escaped by doubling it: " + sql);
  }

  /**
   * A trailing backslash would otherwise escape the closing quote, whichever quote was used.
   * MySQL honours backslash escapes unless NO_BACKSLASH_ESCAPES is set, which it is not here.
   */
  @Test
  void aTrailingBackslashCannotEscapeTheClosingQuote() {
    String sql = memberWithAddress("12 Main St \\").getUpdateSQLString("Sample", null);

    assertTrue(sql.contains("Address = '12 Main St \\\\'"),
               "the backslash should be doubled: " + sql);
  }

  /**
   * Neither builder escapes or quotes by hand any more - both go through {@code sqlLiteral}.
   *
   * <p>A source scan rather than a generated-SQL comparison, because the insert builder always
   * hashes a password and so needs a live SessionData; and because drift is the actual risk here.
   * These two methods carry "reflect any change in the other" comments and drifted anyway, which
   * is how the double-quote hole appeared.
   */
  @Test
  void neitherBuilderEscapesByHand() throws Exception {
    String source = new String(java.nio.file.Files.readAllBytes(
      java.nio.file.Path.of("src/main/java/com/gledhills/calendar/store/Roster.java")));

    //strip comments, so the explanation of the old behaviour is not mistaken for the behaviour
    String code = source.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");

    assertFalse(code.contains("replaceAll(\"'\", \"''\")"),
                "escaping belongs in sqlLiteral, not inline in a builder");
    assertFalse(code.contains("append(\" = \\\"\")"),
                "a member value must never be wrapped in double quotes");
    assertEquals(2, code.split("sqlLiteral\\(", -1).length - 1 - 1,
                 "both builders should call sqlLiteral (plus its own declaration)");
  }

  /** A null field is an empty literal rather than the word null or an unquoted gap. */
  @Test
  void aNullFieldBecomesAnEmptyLiteral() {
    String sql = memberWithAddress(null).getUpdateSQLString("Sample", null);

    assertTrue(sql.contains("Address = ''"), "null should write an empty string: " + sql);
    assertFalse(sql.contains("Address = null"), sql);
  }
}
