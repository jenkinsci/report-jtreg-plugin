package io.jenkins.plugins.report.jtreg.main.comparator;

import com.google.gson.Gson;
import io.jenkins.plugins.report.jtreg.Constants;
import io.jenkins.plugins.report.jtreg.formatters.HtmlFormatter;
import io.jenkins.plugins.report.jtreg.model.Report;
import io.jenkins.plugins.report.jtreg.model.Suite;
import io.jenkins.plugins.report.jtreg.model.SuiteTests;
import io.jenkins.plugins.report.jtreg.model.TestStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisabledOnOs(value = OS.WINDOWS, disabledReason = "The comparator expects Unix-style Jenkins build paths")
class FailedTestsTest {

    @TempDir
    Path jobs;

    @Test
    void compareTooltipsMatchTheirBuildColumns() throws Exception {
        File zulu = createBuild("zulu", "42", List.of("ZuluTest"));
        File alpha = createBuild("alpha", "7", List.of("AlphaTest"));
        File india = createBuild("india", "25", List.of("IndiaTest"));

        String html = printFailedTable(Options.Operations.Compare, List.of(zulu, alpha, india));

        assertTrue(html.contains("id='legend-1'><a href='#table-1'>1:</a></b> "
                + "<span class='NameBuildLineWrap'><a class='NameBuildLine' href='https://jenkins.example/job/alpha'"));
        assertTrue(html.contains("id='failed-AlphaTest-alpha-7'"));
        assertTrue(html.contains("id='failed-IndiaTest-india-25'"));
        assertTrue(html.contains("id='failed-ZuluTest-zulu-42'"));
    }

    @Test
    void listTooltipsUseTheBuildFromTheirRow() throws Exception {
        File build = createBuild("alpha", "7", List.of("FirstTest", "SecondTest"));

        String html = printFailedTable(Options.Operations.List, List.of(build));

        assertTrue(html.contains("id='failed-FirstTest-alpha-7'"));
        assertTrue(html.contains("id='failed-SecondTest-alpha-7'"));
    }

    private File createBuild(String job, String number, List<String> failures) throws Exception {
        Path build = Files.createDirectories(jobs.resolve(job).resolve("builds").resolve(number));
        var problems = new ArrayList<io.jenkins.plugins.report.jtreg.model.Test>();
        for (String failure : failures) {
            problems.add(new io.jenkins.plugins.report.jtreg.model.Test(failure, TestStatus.FAILED, "Failed", List.of()));
        }
        var report = new Report(0, 0, failures.size(), 0, failures.size(), problems);
        Gson gson = new Gson();
        Files.writeString(build.resolve("jtreg-" + Constants.REPORT_JSON), gson.toJson(List.of(new Suite("suite", report))));
        Files.writeString(build.resolve("jtreg-" + Constants.REPORT_TESTS_LIST_JSON), gson.toJson(List.of(new SuiteTests("suite", failures))));
        Files.writeString(build.resolve("build.xml"), "<build><result>FAILURE</result></build>");
        return build.toFile();
    }

    private String printFailedTable(Options.Operations operation, List<File> builds) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Options options = new Options();
        options.setOperation(operation);
        options.setFormatter(new HtmlFormatter(new PrintStream(output)));
        options.setJenkinsUrl("https://jenkins.example");
        options.setExactTestsRegex(".*");
        new FailedTests(options).printFailedTable(new ArrayList<>(builds));
        return output.toString();
    }
}
