void dfs(TreeNode* n, vector<int>& path, vector<string>& out) {
    path.push_back(n->val);
    if (!n->left && !n->right) {
        string s;
        for (size_t i = 0; i < path.size(); i++) {
            if (i) s += "->";
            s += to_string(path[i]);
        }
        out.push_back(s);
    }
    if (n->left) dfs(n->left, path, out);
    if (n->right) dfs(n->right, path, out);
    path.pop_back();
}

vector<string> solve(TreeNode* root) {
    vector<int> path;
    vector<string> out;
    if (root) dfs(root, path, out);
    return out;
}
