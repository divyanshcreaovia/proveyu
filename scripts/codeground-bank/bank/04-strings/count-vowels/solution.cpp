int solve(string s) {
    int count = 0;
    for (char c : s) {
        char l = (char) tolower((unsigned char) c);
        if (l == 'a' || l == 'e' || l == 'i' || l == 'o' || l == 'u') count++;
    }
    return count;
}
