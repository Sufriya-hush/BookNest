import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class Library {
    // Replace YOUR_MYSQL_PASSWORD with your local MySQL password before running
    private static final String DB_URL = "jdbc:mysql://localhost:3306/booknest";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "YOUR_MYSQL_PASSWORD";

    public Library() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.out.println("MySQL JDBC Driver not found. Check classpath.");
        }
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
    }

    public static int getTotalBooksIssued() {
        String sql = "SELECT COUNT(*) FROM issued_books";
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }
        return 0;
    }

    // Validation helpers
    public Book findBookById(String id) {
        String sql = "SELECT * FROM books WHERE LOWER(id) = LOWER(?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new Book(
                    rs.getString("id"),
                    rs.getString("title"),
                    rs.getString("author"),
                    rs.getInt("available_copies")
                );
            }
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }
        return null;
    }

    public Member findMemberById(String id) {
        String memberSql = "SELECT * FROM members WHERE LOWER(id) = LOWER(?)";
        String issuedSql = "SELECT book_id FROM issued_books WHERE LOWER(member_id) = LOWER(?) AND status = 'ISSUED'";
        try (Connection conn = getConnection();
             PreparedStatement psMember = conn.prepareStatement(memberSql)) {
            psMember.setString(1, id);
            ResultSet rs = psMember.executeQuery();
            if (rs.next()) {
                Member member = new Member(rs.getString("id"), rs.getString("name"));
                try (PreparedStatement psIssued = conn.prepareStatement(issuedSql)) {
                    psIssued.setString(1, id);
                    ResultSet rsIssued = psIssued.executeQuery();
                    while (rsIssued.next()) {
                        member.addBorrowedBook(rsIssued.getString("book_id"));
                    }
                }
                return member;
            }
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }
        return null;
    }

    // Add Book
    public boolean addBook(String id, String title, String author, int copies) {
        if (findBookById(id) != null) {
            System.out.println("Error: Book ID already exists.");
            return false;
        }
        String sql = "INSERT INTO books (id, title, author, available_copies) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, title);
            ps.setString(3, author);
            ps.setInt(4, copies);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
            return false;
        }
    }

    // Add Member
    public boolean addMember(String id, String name) {
        if (findMemberById(id) != null) {
            System.out.println("Error: Member ID already exists.");
            return false;
        }
        String sql = "INSERT INTO members (id, name) VALUES (?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, name);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
            return false;
        }
    }

    // Issue Book
    public boolean issueBook(String memberId, String bookId) {
        Member member = findMemberById(memberId);
        if (member == null) {
            System.out.println("Error: Member not found.");
            return false;
        }

        Book book = findBookById(bookId);
        if (book == null) {
            System.out.println("Error: Book not found.");
            return false;
        }

        if (!member.canBorrow()) {
            System.out.println("Error: Member has reached the maximum borrowing limit of 3 books.");
            return false;
        }

        if (book.getAvailableCopies() <= 0) {
            System.out.println("Error: No copies of this book are available.");
            return false;
        }

        String updateBookSql = "UPDATE books SET available_copies = available_copies - 1 WHERE id = ?";
        String insertIssueSql = "INSERT INTO issued_books (member_id, book_id, status) VALUES (?, ?, 'ISSUED')";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psBook = conn.prepareStatement(updateBookSql);
                 PreparedStatement psIssue = conn.prepareStatement(insertIssueSql)) {
                psBook.setString(1, book.getId());
                psBook.executeUpdate();

                psIssue.setString(1, member.getId());
                psIssue.setString(2, book.getId());
                psIssue.executeUpdate();

                conn.commit();
                int copiesLeft = book.getAvailableCopies() - 1;
                System.out.println("Book \"" + book.getTitle() + "\" issued to " + member.getName() +
                                   ". Copies left: " + copiesLeft);
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
            return false;
        }
    }

    // Return Book & Fine Calculation
    public boolean returnBook(String memberId, String bookId, int daysKept) {
        Member member = findMemberById(memberId);
        if (member == null || !member.getBorrowedBookIds().contains(bookId)) {
            System.out.println("Error: Book not recorded as borrowed by this member.");
            return false;
        }

        Book book = findBookById(bookId);
        if (book == null) return false;

        int fine = 0;
        if (daysKept > 7) {
            int lateDays = daysKept - 7;
            fine = lateDays * 2;
            System.out.println("Late by " + lateDays + " days. Fine = Rs. " + fine);
        } else {
            System.out.println("Returned on time. No fine.");
        }

        String updateBookSql = "UPDATE books SET available_copies = available_copies + 1 WHERE id = ?";
        String updateIssueSql = "UPDATE issued_books SET status = 'RETURNED' WHERE LOWER(member_id) = LOWER(?) AND LOWER(book_id) = LOWER(?) AND status = 'ISSUED' LIMIT 1";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psBook = conn.prepareStatement(updateBookSql);
                 PreparedStatement psIssue = conn.prepareStatement(updateIssueSql)) {
                psBook.setString(1, book.getId());
                psBook.executeUpdate();

                psIssue.setString(1, member.getId());
                psIssue.setString(2, book.getId());
                psIssue.executeUpdate();

                conn.commit();
                System.out.println("Book returned successfully.");
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
            return false;
        }
    }

    // Overloaded Search 1: Search by ID
    public void searchBookById(String id) {
        Book b = findBookById(id);
        if (b != null) {
            System.out.println("Found: " + b);
        } else {
            System.out.println("No book found with ID: " + id);
        }
    }

    // Overloaded Search 2: Search by Title Keyword
    public void searchBookByTitle(String keyword) {
        String sql = "SELECT * FROM books WHERE LOWER(title) LIKE LOWER(?)";
        boolean found = false;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + keyword + "%");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Book b = new Book(
                    rs.getString("id"),
                    rs.getString("title"),
                    rs.getString("author"),
                    rs.getInt("available_copies")
                );
                System.out.println("Found: " + b);
                found = true;
            }
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }
        if (!found) {
            System.out.println("No books matching keyword: " + keyword);
        }
    }

    public void showAll() {
        System.out.println("\n--- All Books ---");
        String booksSql = "SELECT * FROM books";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(booksSql)) {
            boolean hasBooks = false;
            while (rs.next()) {
                hasBooks = true;
                System.out.println(new Book(
                    rs.getString("id"),
                    rs.getString("title"),
                    rs.getString("author"),
                    rs.getInt("available_copies")
                ));
            }
            if (!hasBooks) System.out.println("No books in catalogue.");
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }

        System.out.println("\n--- All Members ---");
        String membersSql = "SELECT id FROM members";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(membersSql)) {
            boolean hasMembers = false;
            while (rs.next()) {
                hasMembers = true;
                Member m = findMemberById(rs.getString("id"));
                if (m != null) System.out.println(m);
            }
            if (!hasMembers) System.out.println("No registered members.");
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }

        System.out.println("\nTotal overall books issued: " + getTotalBooksIssued());
    }
}