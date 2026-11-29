void walk(TreeNode* n, vector<int>& out) {
    if (!n) return;
    walk(n->left, out);
    walk(n->right, out);
    out.push_back(n->val);
}

vector<int> solve(TreeNode* root) {
    vector<int> out;
    walk(root, out);
    return out;
}
