string solve(string s) {
    string out;
    for (char c : s) {
        if (!out.empty() && out.back() == c) out.pop_back();
        else out.push_back(c);
    }
    return out;
}
