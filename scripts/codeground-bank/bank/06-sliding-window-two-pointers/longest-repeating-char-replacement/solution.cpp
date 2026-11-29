int solve(string s, int k) {
    int n = s.size(), best = 0;
    for (int c = 0; c < 26; c++) {
        // longest window where the letters other than c are at most k
        int left = 0, other = 0;
        for (int right = 0; right < n; right++) {
            if (s[right] - 'A' != c) other++;
            while (other > k) {
                if (s[left] - 'A' != c) other--;
                left++;
            }
            best = max(best, right - left + 1);
        }
    }
    return best;
}
