// The declarations of the C++ standard library that change how CDT parses the code, i.e., std::vector<int> x = f(); is a declaration and not a comparison.
// They are given to CDT before every C and C++ file, since the headers of the standard library are not available.
// The classes are declared without members, the functions and the variables are declared as templates, so that they are parsed with template arguments,
// i.e., std::make_unique<T>(x) or std::is_same_v<T, U>, and the macros used in the code stay unexpanded.
// The lines starting with // are removed before parsing.
// offsetof(T, member) is defined as in the compilers, since its first argument is a type, i.e., offsetof(struct ExprList_item, zEName)
#define offsetof(type, member) __builtin_offsetof(type, member)
typedef unsigned long size_t;
typedef long ptrdiff_t;
typedef signed char int8_t;
typedef short int16_t;
typedef int int32_t;
typedef long long int64_t;
typedef unsigned char uint8_t;
typedef unsigned short uint16_t;
typedef unsigned int uint32_t;
typedef unsigned long long uint64_t;
typedef long intptr_t;
typedef unsigned long uintptr_t;
typedef long long intmax_t;
typedef unsigned long long uintmax_t;
namespace std {
using ::size_t;
using ::ptrdiff_t;
using ::int8_t;
using ::int16_t;
using ::int32_t;
using ::int64_t;
using ::uint8_t;
using ::uint16_t;
using ::uint32_t;
using ::uint64_t;
using ::intptr_t;
using ::uintptr_t;
using ::intmax_t;
using ::uintmax_t;
typedef decltype(nullptr) nullptr_t;
struct max_align_t;
enum class byte : unsigned char;
// <string>, <string_view>
template<class... __rm_t__> struct basic_string;
template<class... __rm_t__> struct basic_string_view;
template<class... __rm_t__> struct char_traits;
struct string;
struct wstring;
struct u8string;
struct u16string;
struct u32string;
struct string_view;
struct wstring_view;
template<class... __rm_t__> int to_string(...);
template<class... __rm_t__> int to_wstring(...);
template<class... __rm_t__> int stoi(...);
template<class... __rm_t__> int stol(...);
template<class... __rm_t__> int stoll(...);
template<class... __rm_t__> int stoul(...);
template<class... __rm_t__> int stoull(...);
template<class... __rm_t__> int stof(...);
template<class... __rm_t__> int stod(...);
template<class... __rm_t__> int getline(...);
// containers
template<class... __rm_t__> struct vector;
template<class... __rm_t__> struct array;
template<class... __rm_t__> struct deque;
template<class... __rm_t__> struct list;
template<class... __rm_t__> struct forward_list;
template<class... __rm_t__> struct map;
template<class... __rm_t__> struct multimap;
template<class... __rm_t__> struct set;
template<class... __rm_t__> struct multiset;
template<class... __rm_t__> struct unordered_map;
template<class... __rm_t__> struct unordered_multimap;
template<class... __rm_t__> struct unordered_set;
template<class... __rm_t__> struct unordered_multiset;
template<class... __rm_t__> struct stack;
template<class... __rm_t__> struct queue;
template<class... __rm_t__> struct priority_queue;
template<class... __rm_t__> struct span;
template<class... __rm_t__> struct bitset;
template<class... __rm_t__> struct valarray;
template<class... __rm_t__> struct initializer_list;
template<class... __rm_t__> struct allocator;
template<class... __rm_t__> struct allocator_traits;
// <utility>, <tuple>, <optional>, <variant>, <any>
template<class... __rm_t__> struct pair;
template<class... __rm_t__> struct tuple;
template<class... __rm_t__> struct tuple_size;
template<class... __rm_t__> struct tuple_element;
template<class... __rm_t__> struct tuple_element_t;
template<class... __rm_t__> struct optional;
template<class... __rm_t__> struct variant;
template<class... __rm_t__> struct variant_alternative_t;
template<class... __rm_t__> struct in_place_type_t;
template<class... __rm_t__> struct integer_sequence;
template<class... __rm_t__> struct index_sequence;
template<class... __rm_t__> struct make_index_sequence;
template<class... __rm_t__> struct index_sequence_for;
struct monostate;
struct any;
struct nullopt_t;
struct in_place_t;
struct piecewise_construct_t;
template<class... __rm_t__> int move(...);
template<class... __rm_t__> int forward(...);
template<class... __rm_t__> int move_if_noexcept(...);
template<class... __rm_t__> int swap(...);
template<class... __rm_t__> int exchange(...);
template<class... __rm_t__> int as_const(...);
template<class... __rm_t__> int declval(...);
template<class... __rm_t__> int make_pair(...);
template<class... __rm_t__> int make_tuple(...);
template<class... __rm_t__> int forward_as_tuple(...);
template<class... __rm_t__> int tie(...);
template<class... __rm_t__> int tuple_cat(...);
template<class... __rm_t__> int get(...);
template<class... __rm_t__> int get_if(...);
template<class... __rm_t__> int holds_alternative(...);
template<class... __rm_t__> int visit(...);
template<class... __rm_t__> int apply(...);
template<class... __rm_t__> int make_optional(...);
template<class... __rm_t__> int make_from_tuple(...);
template<class... __rm_t__> int any_cast(...);
template<class... __rm_t__> int make_any(...);
template<class... __rm_t__> int to_underlying(...);
// <memory>
template<class... __rm_t__> struct unique_ptr;
template<class... __rm_t__> struct shared_ptr;
template<class... __rm_t__> struct weak_ptr;
template<class... __rm_t__> struct enable_shared_from_this;
template<class... __rm_t__> struct default_delete;
template<class... __rm_t__> struct owner_less;
template<class... __rm_t__> struct pointer_traits;
template<class... __rm_t__> int make_unique(...);
template<class... __rm_t__> int make_unique_for_overwrite(...);
template<class... __rm_t__> int make_shared(...);
template<class... __rm_t__> int allocate_shared(...);
template<class... __rm_t__> int static_pointer_cast(...);
template<class... __rm_t__> int dynamic_pointer_cast(...);
template<class... __rm_t__> int const_pointer_cast(...);
template<class... __rm_t__> int reinterpret_pointer_cast(...);
template<class... __rm_t__> int addressof(...);
template<class... __rm_t__> int construct_at(...);
template<class... __rm_t__> int destroy_at(...);
// <functional>
template<class... __rm_t__> struct function;
template<class... __rm_t__> struct move_only_function;
template<class... __rm_t__> struct reference_wrapper;
template<class... __rm_t__> struct hash;
template<class... __rm_t__> struct less;
template<class... __rm_t__> struct less_equal;
template<class... __rm_t__> struct greater;
template<class... __rm_t__> struct greater_equal;
template<class... __rm_t__> struct equal_to;
template<class... __rm_t__> struct not_equal_to;
template<class... __rm_t__> struct plus;
template<class... __rm_t__> struct minus;
template<class... __rm_t__> struct multiplies;
template<class... __rm_t__> struct identity;
template<class... __rm_t__> int bind(...);
template<class... __rm_t__> int bind_front(...);
template<class... __rm_t__> int invoke(...);
template<class... __rm_t__> int ref(...);
template<class... __rm_t__> int cref(...);
template<class... __rm_t__> int mem_fn(...);
template<class... __rm_t__> int not_fn(...);
// <iterator>, <algorithm>, <numeric>
template<class... __rm_t__> struct iterator_traits;
template<class... __rm_t__> struct reverse_iterator;
template<class... __rm_t__> struct move_iterator;
template<class... __rm_t__> struct back_insert_iterator;
template<class... __rm_t__> struct insert_iterator;
template<class... __rm_t__> struct istream_iterator;
template<class... __rm_t__> struct ostream_iterator;
template<class... __rm_t__> int begin(...);
template<class... __rm_t__> int end(...);
template<class... __rm_t__> int cbegin(...);
template<class... __rm_t__> int cend(...);
template<class... __rm_t__> int rbegin(...);
template<class... __rm_t__> int rend(...);
template<class... __rm_t__> int size(...);
template<class... __rm_t__> int ssize(...);
template<class... __rm_t__> int empty(...);
template<class... __rm_t__> int data(...);
template<class... __rm_t__> int next(...);
template<class... __rm_t__> int prev(...);
template<class... __rm_t__> int advance(...);
template<class... __rm_t__> int distance(...);
template<class... __rm_t__> int back_inserter(...);
template<class... __rm_t__> int front_inserter(...);
template<class... __rm_t__> int inserter(...);
template<class... __rm_t__> int make_move_iterator(...);
template<class... __rm_t__> int min(...);
template<class... __rm_t__> int max(...);
template<class... __rm_t__> int minmax(...);
template<class... __rm_t__> int clamp(...);
template<class... __rm_t__> int sort(...);
template<class... __rm_t__> int stable_sort(...);
template<class... __rm_t__> int partial_sort(...);
template<class... __rm_t__> int nth_element(...);
template<class... __rm_t__> int find(...);
template<class... __rm_t__> int find_if(...);
template<class... __rm_t__> int find_if_not(...);
template<class... __rm_t__> int count(...);
template<class... __rm_t__> int count_if(...);
template<class... __rm_t__> int all_of(...);
template<class... __rm_t__> int any_of(...);
template<class... __rm_t__> int none_of(...);
template<class... __rm_t__> int for_each(...);
template<class... __rm_t__> int transform(...);
template<class... __rm_t__> int copy(...);
template<class... __rm_t__> int copy_if(...);
template<class... __rm_t__> int copy_n(...);
template<class... __rm_t__> int fill(...);
template<class... __rm_t__> int fill_n(...);
template<class... __rm_t__> int generate(...);
template<class... __rm_t__> int remove(...);
template<class... __rm_t__> int remove_if(...);
template<class... __rm_t__> int erase(...);
template<class... __rm_t__> int erase_if(...);
template<class... __rm_t__> int replace(...);
template<class... __rm_t__> int replace_if(...);
template<class... __rm_t__> int reverse(...);
template<class... __rm_t__> int rotate(...);
template<class... __rm_t__> int unique(...);
template<class... __rm_t__> int shuffle(...);
template<class... __rm_t__> int partition(...);
template<class... __rm_t__> int stable_partition(...);
template<class... __rm_t__> int lower_bound(...);
template<class... __rm_t__> int upper_bound(...);
template<class... __rm_t__> int equal_range(...);
template<class... __rm_t__> int binary_search(...);
template<class... __rm_t__> int min_element(...);
template<class... __rm_t__> int max_element(...);
template<class... __rm_t__> int minmax_element(...);
template<class... __rm_t__> int equal(...);
template<class... __rm_t__> int mismatch(...);
template<class... __rm_t__> int search(...);
template<class... __rm_t__> int includes(...);
template<class... __rm_t__> int set_union(...);
template<class... __rm_t__> int set_intersection(...);
template<class... __rm_t__> int set_difference(...);
template<class... __rm_t__> int merge(...);
template<class... __rm_t__> int is_sorted(...);
template<class... __rm_t__> int lexicographical_compare(...);
template<class... __rm_t__> int accumulate(...);
template<class... __rm_t__> int reduce(...);
template<class... __rm_t__> int inner_product(...);
template<class... __rm_t__> int partial_sum(...);
template<class... __rm_t__> int iota(...);
template<class... __rm_t__> int gcd(...);
template<class... __rm_t__> int lcm(...);
template<class... __rm_t__> int midpoint(...);
template<class... __rm_t__> int bit_cast(...);
template<class... __rm_t__> int popcount(...);
template<class... __rm_t__> int has_single_bit(...);
template<class... __rm_t__> int bit_width(...);
// <type_traits>, <limits>, <ratio>, <compare>
template<class... __rm_t__> struct numeric_limits;
template<class... __rm_t__> struct integral_constant;
template<class... __rm_t__> struct bool_constant;
struct true_type;
struct false_type;
template<class... __rm_t__> struct is_same;
template<class... __rm_t__> struct is_base_of;
template<class... __rm_t__> struct is_convertible;
template<class... __rm_t__> struct is_integral;
template<class... __rm_t__> struct is_floating_point;
template<class... __rm_t__> struct is_arithmetic;
template<class... __rm_t__> struct is_signed;
template<class... __rm_t__> struct is_unsigned;
template<class... __rm_t__> struct is_enum;
template<class... __rm_t__> struct is_pointer;
template<class... __rm_t__> struct is_reference;
template<class... __rm_t__> struct is_const;
template<class... __rm_t__> struct is_void;
template<class... __rm_t__> struct is_class;
template<class... __rm_t__> struct is_trivially_copyable;
template<class... __rm_t__> struct is_constructible;
template<class... __rm_t__> struct is_default_constructible;
template<class... __rm_t__> struct is_copy_constructible;
template<class... __rm_t__> struct is_move_constructible;
template<class... __rm_t__> struct is_invocable;
template<class... __rm_t__> struct enable_if;
template<class... __rm_t__> struct enable_if_t;
template<class... __rm_t__> struct conditional;
template<class... __rm_t__> struct conditional_t;
template<class... __rm_t__> struct decay;
template<class... __rm_t__> struct decay_t;
template<class... __rm_t__> struct remove_reference;
template<class... __rm_t__> struct remove_reference_t;
template<class... __rm_t__> struct remove_const;
template<class... __rm_t__> struct remove_const_t;
template<class... __rm_t__> struct remove_cv;
template<class... __rm_t__> struct remove_cv_t;
template<class... __rm_t__> struct remove_cvref;
template<class... __rm_t__> struct remove_cvref_t;
template<class... __rm_t__> struct remove_pointer;
template<class... __rm_t__> struct remove_pointer_t;
template<class... __rm_t__> struct add_const;
template<class... __rm_t__> struct add_const_t;
template<class... __rm_t__> struct add_pointer_t;
template<class... __rm_t__> struct add_lvalue_reference_t;
template<class... __rm_t__> struct underlying_type;
template<class... __rm_t__> struct underlying_type_t;
template<class... __rm_t__> struct make_signed_t;
template<class... __rm_t__> struct make_unsigned_t;
template<class... __rm_t__> struct common_type;
template<class... __rm_t__> struct common_type_t;
template<class... __rm_t__> struct invoke_result;
template<class... __rm_t__> struct invoke_result_t;
template<class... __rm_t__> struct result_of;
template<class... __rm_t__> struct void_t;
template<class... __rm_t__> struct type_identity;
template<class... __rm_t__> struct type_identity_t;
template<class... __rm_t__> struct ratio;
template<class... __rm_t__> constexpr bool is_same_v = false;
template<class... __rm_t__> constexpr bool is_base_of_v = false;
template<class... __rm_t__> constexpr bool is_convertible_v = false;
template<class... __rm_t__> constexpr bool is_integral_v = false;
template<class... __rm_t__> constexpr bool is_floating_point_v = false;
template<class... __rm_t__> constexpr bool is_arithmetic_v = false;
template<class... __rm_t__> constexpr bool is_signed_v = false;
template<class... __rm_t__> constexpr bool is_unsigned_v = false;
template<class... __rm_t__> constexpr bool is_enum_v = false;
template<class... __rm_t__> constexpr bool is_pointer_v = false;
template<class... __rm_t__> constexpr bool is_reference_v = false;
template<class... __rm_t__> constexpr bool is_const_v = false;
template<class... __rm_t__> constexpr bool is_void_v = false;
template<class... __rm_t__> constexpr bool is_class_v = false;
template<class... __rm_t__> constexpr bool is_trivially_copyable_v = false;
template<class... __rm_t__> constexpr bool is_constructible_v = false;
template<class... __rm_t__> constexpr bool is_default_constructible_v = false;
template<class... __rm_t__> constexpr bool is_copy_constructible_v = false;
template<class... __rm_t__> constexpr bool is_move_constructible_v = false;
template<class... __rm_t__> constexpr bool is_invocable_v = false;
template<class... __rm_t__> constexpr bool is_empty_v = false;
template<class... __rm_t__> constexpr bool is_abstract_v = false;
template<class... __rm_t__> constexpr bool is_standard_layout_v = false;
template<class... __rm_t__> constexpr bool is_trivial_v = false;
template<class... __rm_t__> constexpr bool is_polymorphic_v = false;
template<class... __rm_t__> constexpr bool is_nothrow_move_constructible_v = false;
template<class... __rm_t__> constexpr bool is_lvalue_reference_v = false;
template<class... __rm_t__> constexpr bool is_rvalue_reference_v = false;
template<class... __rm_t__> constexpr bool is_member_pointer_v = false;
template<class... __rm_t__> constexpr bool is_function_v = false;
template<class... __rm_t__> constexpr bool is_array_v = false;
template<class... __rm_t__> constexpr bool is_aggregate_v = false;
template<class... __rm_t__> constexpr bool conjunction_v = false;
template<class... __rm_t__> constexpr bool disjunction_v = false;
template<class... __rm_t__> constexpr bool negation_v = false;
template<class... __rm_t__> constexpr size_t tuple_size_v = 0;
template<class... __rm_t__> constexpr size_t alignment_of_v = 0;
template<class... __rm_t__> constexpr size_t extent_v = 0;
template<class... __rm_t__> constexpr size_t variant_size_v = 0;
struct strong_ordering;
struct weak_ordering;
struct partial_ordering;
// <exception>, <stdexcept>, <system_error>
struct exception;
struct exception_ptr;
struct runtime_error;
struct logic_error;
struct invalid_argument;
struct out_of_range;
struct length_error;
struct domain_error;
struct range_error;
struct overflow_error;
struct underflow_error;
struct bad_alloc;
struct bad_cast;
struct bad_function_call;
struct bad_optional_access;
struct bad_variant_access;
struct system_error;
struct error_code;
struct error_category;
enum class errc;
template<class... __rm_t__> int make_exception_ptr(...);
template<class... __rm_t__> int rethrow_exception(...);
template<class... __rm_t__> int current_exception(...);
// <thread>, <mutex>, <atomic>, <future>, <condition_variable>
struct thread;
struct jthread;
struct mutex;
struct recursive_mutex;
struct timed_mutex;
struct shared_mutex;
struct condition_variable;
struct condition_variable_any;
struct once_flag;
template<class... __rm_t__> struct lock_guard;
template<class... __rm_t__> struct unique_lock;
template<class... __rm_t__> struct shared_lock;
template<class... __rm_t__> struct scoped_lock;
template<class... __rm_t__> struct atomic;
template<class... __rm_t__> struct atomic_ref;
struct atomic_flag;
enum memory_order : int;
template<class... __rm_t__> struct future;
template<class... __rm_t__> struct shared_future;
template<class... __rm_t__> struct promise;
template<class... __rm_t__> struct packaged_task;
template<class... __rm_t__> int async(...);
template<class... __rm_t__> int call_once(...);
template<class... __rm_t__> int lock(...);
namespace this_thread {
template<class... __rm_t__> int sleep_for(...);
template<class... __rm_t__> int sleep_until(...);
template<class... __rm_t__> int get_id(...);
template<class... __rm_t__> int yield(...);
}
// <chrono>
namespace chrono {
template<class... __rm_t__> struct duration;
template<class... __rm_t__> struct time_point;
struct nanoseconds;
struct microseconds;
struct milliseconds;
struct seconds;
struct minutes;
struct hours;
struct days;
struct system_clock;
struct steady_clock;
struct high_resolution_clock;
template<class... __rm_t__> int duration_cast(...);
template<class... __rm_t__> int time_point_cast(...);
}
// <iostream>, <sstream>, <fstream>, <iomanip>
template<class... __rm_t__> struct basic_ostream;
template<class... __rm_t__> struct basic_istream;
template<class... __rm_t__> struct basic_iostream;
template<class... __rm_t__> struct basic_stringstream;
template<class... __rm_t__> struct basic_ostringstream;
template<class... __rm_t__> struct basic_istringstream;
struct ios_base;
struct ostream;
struct istream;
struct iostream;
struct stringstream;
struct ostringstream;
struct istringstream;
struct fstream;
struct ifstream;
struct ofstream;
struct streambuf;
struct wostream;
template<class... __rm_t__> int setw(...);
template<class... __rm_t__> int setprecision(...);
template<class... __rm_t__> int setfill(...);
template<class... __rm_t__> int endl(...);
template<class... __rm_t__> int flush(...);
// <filesystem>, <regex>, <random>, <complex>, <locale>, <source_location>
namespace filesystem {
struct path;
struct directory_entry;
struct directory_iterator;
struct recursive_directory_iterator;
struct filesystem_error;
template<class... __rm_t__> int exists(...);
template<class... __rm_t__> int create_directories(...);
template<class... __rm_t__> int remove_all(...);
template<class... __rm_t__> int file_size(...);
template<class... __rm_t__> int temp_directory_path(...);
}
template<class... __rm_t__> struct basic_regex;
struct regex;
struct smatch;
struct cmatch;
template<class... __rm_t__> int regex_match(...);
template<class... __rm_t__> int regex_search(...);
template<class... __rm_t__> int regex_replace(...);
struct random_device;
struct mt19937;
struct mt19937_64;
struct default_random_engine;
template<class... __rm_t__> struct uniform_int_distribution;
template<class... __rm_t__> struct uniform_real_distribution;
template<class... __rm_t__> struct normal_distribution;
template<class... __rm_t__> struct bernoulli_distribution;
template<class... __rm_t__> struct complex;
struct locale;
struct source_location;
struct type_info;
struct type_index;
}
// the format macros of <inttypes.h>, which are string literals concatenated with the literals around them, i.e., "%09" PRId64
#define PRId8 "hhd"
#define PRId16 "hd"
#define PRId32 "d"
#define PRId64 "lld"
#define PRIdPTR "ld"
#define PRIdMAX "jd"
#define PRIi8 "hhi"
#define PRIi16 "hi"
#define PRIi32 "i"
#define PRIi64 "lli"
#define PRIiPTR "li"
#define PRIiMAX "ji"
#define PRIo8 "hho"
#define PRIo16 "ho"
#define PRIo32 "o"
#define PRIo64 "llo"
#define PRIoPTR "lo"
#define PRIoMAX "jo"
#define PRIu8 "hhu"
#define PRIu16 "hu"
#define PRIu32 "u"
#define PRIu64 "llu"
#define PRIuPTR "lu"
#define PRIuMAX "ju"
#define PRIx8 "hhx"
#define PRIx16 "hx"
#define PRIx32 "x"
#define PRIx64 "llx"
#define PRIxPTR "lx"
#define PRIxMAX "jx"
#define PRIX8 "hhX"
#define PRIX16 "hX"
#define PRIX32 "X"
#define PRIX64 "llX"
#define PRIXPTR "lX"
#define PRIXMAX "jX"
#define PRIdLEAST8 "hhd"
#define PRIdFAST8 "hhd"
#define PRIdLEAST16 "hd"
#define PRIdFAST16 "hd"
#define PRIdLEAST32 "d"
#define PRIdFAST32 "d"
#define PRIdLEAST64 "lld"
#define PRIdFAST64 "lld"
#define PRIiLEAST8 "hhi"
#define PRIiFAST8 "hhi"
#define PRIiLEAST16 "hi"
#define PRIiFAST16 "hi"
#define PRIiLEAST32 "i"
#define PRIiFAST32 "i"
#define PRIiLEAST64 "lli"
#define PRIiFAST64 "lli"
#define PRIoLEAST8 "hho"
#define PRIoFAST8 "hho"
#define PRIoLEAST16 "ho"
#define PRIoFAST16 "ho"
#define PRIoLEAST32 "o"
#define PRIoFAST32 "o"
#define PRIoLEAST64 "llo"
#define PRIoFAST64 "llo"
#define PRIuLEAST8 "hhu"
#define PRIuFAST8 "hhu"
#define PRIuLEAST16 "hu"
#define PRIuFAST16 "hu"
#define PRIuLEAST32 "u"
#define PRIuFAST32 "u"
#define PRIuLEAST64 "llu"
#define PRIuFAST64 "llu"
#define PRIxLEAST8 "hhx"
#define PRIxFAST8 "hhx"
#define PRIxLEAST16 "hx"
#define PRIxFAST16 "hx"
#define PRIxLEAST32 "x"
#define PRIxFAST32 "x"
#define PRIxLEAST64 "llx"
#define PRIxFAST64 "llx"
#define PRIXLEAST8 "hhX"
#define PRIXFAST8 "hhX"
#define PRIXLEAST16 "hX"
#define PRIXFAST16 "hX"
#define PRIXLEAST32 "X"
#define PRIXFAST32 "X"
#define PRIXLEAST64 "llX"
#define PRIXFAST64 "llX"
#define SCNd8 "hhd"
#define SCNd16 "hd"
#define SCNd32 "d"
#define SCNd64 "lld"
#define SCNdPTR "ld"
#define SCNdMAX "jd"
#define SCNi8 "hhi"
#define SCNi16 "hi"
#define SCNi32 "i"
#define SCNi64 "lli"
#define SCNiPTR "li"
#define SCNiMAX "ji"
#define SCNo8 "hho"
#define SCNo16 "ho"
#define SCNo32 "o"
#define SCNo64 "llo"
#define SCNoPTR "lo"
#define SCNoMAX "jo"
#define SCNu8 "hhu"
#define SCNu16 "hu"
#define SCNu32 "u"
#define SCNu64 "llu"
#define SCNuPTR "lu"
#define SCNuMAX "ju"
#define SCNx8 "hhx"
#define SCNx16 "hx"
#define SCNx32 "x"
#define SCNx64 "llx"
#define SCNxPTR "lx"
#define SCNxMAX "jx"
