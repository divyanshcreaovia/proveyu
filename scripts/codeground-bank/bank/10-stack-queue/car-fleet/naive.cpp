int solve(int target, vector<int>& position, vector<int>& speed) {
    int n = position.size(), fleets = 0;
    for (int i = 0; i < n; i++) {
        bool lead = true;  // no car ahead arrives at the same time or later
        for (int j = 0; j < n && lead; j++)
            if (position[j] > position[i] && (long long)(target - position[j]) * speed[i] >= (long long)(target - position[i]) * speed[j])
                lead = false;
        fleets += lead;
    }
    return fleets;
}
