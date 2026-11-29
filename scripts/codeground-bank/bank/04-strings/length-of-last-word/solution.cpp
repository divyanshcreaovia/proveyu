int solve(string s) {
    int i = (int) s.size() - 1;
    while (i >= 0 && s[i] == ' ') i--;
    int len = 0;
    while (i >= 0 && s[i] != ' ') { i--; len++; }
    return len;
}
