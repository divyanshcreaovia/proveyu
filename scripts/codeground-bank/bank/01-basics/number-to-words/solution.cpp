static const char* SMALL[] = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
    "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"};
static const char* TENS_W[] = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"};

static void add(string& out, const string& w) {
    if (!out.empty()) out += ' ';
    out += w;
}

static void group(string& out, int n) {
    if (n >= 100) { add(out, SMALL[n / 100]); add(out, "Hundred"); n %= 100; }
    if (n >= 20) { add(out, TENS_W[n / 10]); n %= 10; }
    if (n > 0) add(out, SMALL[n]);
}

string solve(int n) {
    if (n == 0) return "Zero";
    const char* names[] = {"Billion", "Million", "Thousand", ""};
    int units[] = {1000000000, 1000000, 1000, 1};
    string out;
    for (int i = 0; i < 4; i++) {
        int g = n / units[i];
        n %= units[i];
        if (g == 0) continue;
        group(out, g);
        if (names[i][0]) add(out, names[i]);
    }
    return out;
}
