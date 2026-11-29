// Checks every substring s[i..j] separately: O(n^2) substrings, each checked from scratch.
bool allDistinct(const string& s, int i, int j) {
    bool seen[128] = {false};
    for (int k = i; k <= j; k++) {
        if (seen[(unsigned char) s[k]]) return false;
        seen[(unsigned char) s[k]] = true;
    }
    return true;
}

int solve(string s) {
    int n = (int) s.size(), best = 0;
    for (int i = 0; i < n; i++)
        for (int j = i; j < n; j++)
            if (allDistinct(s, i, j)) best = max(best, j - i + 1);
    return best;
}
