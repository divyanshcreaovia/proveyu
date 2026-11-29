vector<string> solve(int n) {
    // strings of length k without "11", in increasing order, built by extending from the left
    vector<string> cur = {""};
    for (int k = 0; k < n; k++) {
        vector<string> next;
        for (const string& s : cur) next.push_back(s + "0");
        for (const string& s : cur)
            if (s.empty() || s.back() != '1') next.push_back(s + "1");
        sort(next.begin(), next.end());
        cur = next;
    }
    return cur;
}
