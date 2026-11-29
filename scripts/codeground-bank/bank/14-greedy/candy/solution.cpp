int solve(vector<int>& ratings) {
    // one pass over slopes: count the lengths of the current up and down runs
    int n = ratings.size();
    long long total = 1;
    long long up = 0, down = 0, peak = 0;
    for (int i = 1; i < n; i++) {
        if (ratings[i] > ratings[i - 1]) {
            up++; down = 0; peak = up;
            total += 1 + up;
        } else if (ratings[i] == ratings[i - 1]) {
            up = down = peak = 0;
            total += 1;
        } else {
            up = 0; down++;
            total += 1 + down - (peak >= down ? 1 : 0);
        }
    }
    return (int)total;
}
