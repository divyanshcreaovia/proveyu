vector<string> solve(int n) {
    vector<string> out;
    for (int i = 1; i <= n; i++) {
        string s;
        if (i % 3 == 0) s += "Fizz";
        if (i % 5 == 0) s += "Buzz";
        out.push_back(s.empty() ? to_string(i) : s);
    }
    return out;
}
