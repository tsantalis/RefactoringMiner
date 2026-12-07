// The parts of Catch2 that define code, given to CDT before the C++ files that start a line with TEST_CASE("...") or SCENARIO("..."),
// so that the test cases are functions of the model, as written in the file.
// The test cases are functions with a placeholder name, which the model replaces with the name of the test case, i.e., Insert for TEST_CASE("Insert", "[document]"),
// since Catch2 identifies a test case by its name, and with the attribute Test, which is their annotation in the model, like @Test in Java.
// The sections are blocks whose condition holds their name, i.e., SECTION("empty") { ... } is if (::Catch::Section("empty")) { ... }.
// The assertions, i.e., REQUIRE(a == b), are not defined, so they are parsed as calls.
// The lines starting with // are removed before parsing.
namespace Catch { struct Section { Section(const char* name, const char* description = ""); explicit operator bool() const; }; }
#define TEST_CASE(...) [[Test]] void __rm_catch2_test_case__()
#define SCENARIO(...) [[Test]] void __rm_catch2_test_case__()
#define SECTION(...) if (::Catch::Section(__VA_ARGS__))
#define GIVEN(...) if (::Catch::Section(__VA_ARGS__))
#define AND_GIVEN(...) if (::Catch::Section(__VA_ARGS__))
#define WHEN(...) if (::Catch::Section(__VA_ARGS__))
#define AND_WHEN(...) if (::Catch::Section(__VA_ARGS__))
#define THEN(...) if (::Catch::Section(__VA_ARGS__))
#define AND_THEN(...) if (::Catch::Section(__VA_ARGS__))
