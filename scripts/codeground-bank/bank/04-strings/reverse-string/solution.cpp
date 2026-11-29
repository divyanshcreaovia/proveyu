string solve(string s) {
    int i = 0, j = (int) s.size() - 1;
    while (i < j) swap(s[i++], s[j--]);
    return s;
}
