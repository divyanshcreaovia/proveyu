string solve(int n) {
    string s = "1";
    for (int k = 1; k < n; k++) {
        string t;
        for (size_t i = 0; i < s.size();) {
            size_t j = i;
            while (j < s.size() && s[j] == s[i]) j++;
            t += to_string(j - i);
            t += s[i];
            i = j;
        }
        s = t;
    }
    return s;
}
