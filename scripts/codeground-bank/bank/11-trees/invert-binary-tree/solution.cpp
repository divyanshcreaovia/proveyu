TreeNode* solve(TreeNode* root) {
    if (!root) return nullptr;
    swap(root->left, root->right);
    solve(root->left);
    solve(root->right);
    return root;
}
