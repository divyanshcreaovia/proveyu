int solve(string tasks, int n) {
    // greedy simulation: run the available task with the most copies left; skip idle stretches at once
    long long cnt[26] = {0}, freeAt[26] = {0};
    for (char c : tasks) cnt[c - 'A']++;
    long long t = 0;
    int left = tasks.size();
    while (left > 0) {
        int best = -1;
        for (int c = 0; c < 26; c++)
            if (cnt[c] > 0 && freeAt[c] <= t && (best < 0 || cnt[c] > cnt[best])) best = c;
        if (best < 0) {
            long long nxt = LLONG_MAX;
            for (int c = 0; c < 26; c++) if (cnt[c] > 0) nxt = min(nxt, freeAt[c]);
            t = nxt;
            continue;
        }
        cnt[best]--; left--;
        freeAt[best] = t + n + 1;
        t++;
    }
    return (int)t;
}
