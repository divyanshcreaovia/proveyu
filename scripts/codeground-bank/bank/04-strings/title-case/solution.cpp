string solve(string s) {
    for (size_t i = 0; i < s.size(); i++) {
        if (i == 0 || s[i - 1] == ' ') s[i] = (char) toupper((unsigned char) s[i]);
        else s[i] = (char) tolower((unsigned char) s[i]);
    }
    return s;
}
