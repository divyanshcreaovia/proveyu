bool solve(string s) {
    int i = 0, j = (int) s.size() - 1;
    while (i < j) {
        if (!isalnum((unsigned char) s[i])) { i++; continue; }
        if (!isalnum((unsigned char) s[j])) { j--; continue; }
        if (tolower((unsigned char) s[i]) != tolower((unsigned char) s[j])) return false;
        i++; j--;
    }
    return true;
}
