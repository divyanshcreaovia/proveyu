bool solve(string s, string goal) {
    int n = (int) s.size();
    if ((int) goal.size() != n) return false;
    for (int k = 0; k < n; k++) {
        int i = 0;
        while (i < n && s[(k + i) % n] == goal[i]) i++;
        if (i == n) return true;
    }
    return false;
}
