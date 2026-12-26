package com.ecommerce.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dao.UserDaoImpl;
import com.ecommerce.dao.interfaces.UserDao;
import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserReportRow;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.repositories.interfaces.UserRepository;

/** {@link UserRepository} backed by {@link UserDao}, which has the queries. */
public class UserRepositoryImpl implements UserRepository {

    private final UserDao userDao = new UserDaoImpl();

    @Override
    public Optional<User> findById(long id) {
        return Optional.ofNullable(userDao.findById(id));
    }

    @Override
    public User getReference(long id) {
        return userDao.getReference(id);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return Optional.ofNullable(userDao.findByEmail(normalize(email)));
    }

    @Override
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    @Override
    public Optional<User> findBySocialId(AuthProvider provider, String socialId) {
        return Optional.ofNullable(userDao.findBySocialId(provider, socialId));
    }

    @Override
    public List<User> findByUserType(UserType type) {
        return userDao.findByUserTypes(List.of(type));
    }

    @Override
    public List<User> findStaff() {
        return userDao.findByUserTypes(UserType.staffTypes());
    }

    @Override
    public List<User> findBySupervisor(long supervisorId) {
        return userDao.findBySupervisorId(supervisorId);
    }

    @Override
    public Optional<Long> findSupervisorId(long userId) {
        return Optional.ofNullable(userDao.findSupervisorId(userId));
    }

    @Override
    public List<User> findRecent(int limit) {
        return userDao.findRecent(limit);
    }

    @Override
    public List<UserReportRow> findForReport(String search, UserType userType, LocalDateTime from, LocalDateTime to) {
        return userDao.findForReport(search, userType, from, to);
    }

    @Override
    public long countByUserType(UserType type) {
        return userDao.countByUserTypes(List.of(type));
    }

    @Override
    public long countStaff() {
        return userDao.countByUserTypes(UserType.staffTypes());
    }

    @Override
    public long countRegisteredSince(LocalDateTime since) {
        return userDao.countRegisteredSince(since);
    }

    @Override
    public void save(User _user) {
        userDao.save(_user);
    }

    @Override
    public void updateSocialId(long userId, AuthProvider provider, String socialId) {
        userDao.updateSocialId(userId, provider, socialId);
    }

    @Override
    public void updateVerifiedPhone(long userId, String phone) {
        userDao.updateVerifiedPhone(userId, phone);
    }

    @Override
    public void updateUserType(long userId, UserType type) {
        userDao.updateUserType(userId, type);
    }

    @Override
    public void updateSupervisor(long userId, Long supervisorId) {
        userDao.updateSupervisor(userId, supervisorId);
    }

    @Override
    public void updateActive(long userId, boolean active) {
        userDao.updateActive(userId, active);
    }

    @Override
    public boolean updatePasswordHash(String email, String passwordHash) {
        return userDao.updatePasswordHash(normalize(email), passwordHash) > 0;
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
